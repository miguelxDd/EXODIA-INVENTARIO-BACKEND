package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.ReservaVentaService;
import com.exodia.inventario.exception.ReservaVentaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.ReservarVentaRequest;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class BrechasBackendIntegrationTest extends AlmacenIntegrationBase {

    @Autowired private ReservaVentaService reservaVentas;

    @BeforeEach
    void preparar() throws Exception {
        prepararEscenario("BRE");
    }

    @Test
    void unCodigoPreimpresoSirveParaRecibirUnaSolaVez() throws Exception {
        JsonNode rango = datos(enviar("/api/v1/etiquetas/rangos", "{\"cantidad\":2}"));
        String codigo = rango.at("/codigos/0").asText();

        JsonNode recepcion = datos(recibirEn(ubicacionId, 4101, 5, ",\"codigoBarras\":\"" + codigo + "\"", null)
                .andExpect(status().isCreated()));

        assertEquals(codigo, recepcion.at("/lineas/0/codigoBarras").asText());
        String inventado = codigo.substring(0, codigo.length() - 3) + "999";
        recibirEn(ubicacionId, 4101, 5, ",\"codigoBarras\":\"" + inventado + "\"", null)
                .andExpect(status().is4xxClientError());
    }

    @Test
    void lasListasFiltranYAceptanLosNombresDePaginaAntiguos() throws Exception {
        recibirEn(ubicacionId, 4102, 5, "", null).andExpect(status().isCreated());
        String numero = datos(consultar("/api/v1/recepciones?bodegaId=" + bodegaId)).at("/contenido/0/numeroRecepcion")
                .asText();

        assertEquals(1, datos(consultar("/api/v1/recepciones?bodegaId=" + bodegaId + "&numero=" + numero))
                .get("totalElementos").asInt());
        assertEquals(0, datos(consultar("/api/v1/recepciones?bodegaId=" + bodegaId + "&estado=ANULADA"))
                .get("totalElementos").asInt());
        assertEquals(0, datos(consultar("/api/v1/recepciones?bodegaId=" + bodegaId + "&hasta=2000-01-01"))
                .get("totalElementos").asInt());
        for (String parametros : new String[]{"tamanio=1", "size=1", "tamano=1"}) {
            assertEquals(1, datos(consultar("/api/v1/recepciones?" + parametros)).get("tamanio").asInt(), parametros);
        }
        assertEquals(1, datos(consultar("/api/v1/mermas?tamanio=1")).get("tamanio").asInt());
        for (String lista : new String[]{"transferencias", "ajustes", "picking", "conteos", "reservas"}) {
            consultar("/api/v1/" + lista + "?bodegaId=" + bodegaId + "&estado=PENDIENTE&desde=2000-01-01")
                    .andExpect(status().isOk());
        }
        consultar("/api/v1/lotes/buscar?texto=%25&tamanio=2").andExpect(status().isOk());
    }

    @Test
    void laRecepcionMuestraSuMerma() throws Exception {
        JsonNode recepcion = datos(recibirEn(ubicacionId, 4103, 10, ",\"cantidadMerma\":2", null)
                .andExpect(status().isCreated()));

        assertEquals(2, recepcion.at("/lineas/0/cantidadMerma").asInt());
    }

    @Test
    void losMotivosRepetidosSeExplicanYSePuedenReactivar() throws Exception {
        String codigo = codigo("MOT");
        String cuerpo = "{\"codigo\":\"" + codigo + "\",\"nombre\":\"Prueba\"}";
        long id = datos(enviar("/api/v1/motivos-ajuste", cuerpo).andExpect(status().isCreated())).get("id").asLong();
        enviar("/api/v1/motivos-ajuste", cuerpo).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigoError").value("INV-049"));

        pedir(delete("/api/v1/motivos-ajuste/" + id + "/desactivar"), "").andExpect(status().isNoContent());

        assertFalse(datos(consultar("/api/v1/motivos-ajuste")).toString().contains(codigo));
        assertTrue(datos(consultar("/api/v1/motivos-ajuste?incluirInactivos=true")).toString().contains(codigo));
        parchar("/api/v1/motivos-ajuste/" + id + "/reactivar", "{}").andExpect(status().isOk());
        assertTrue(datos(consultar("/api/v1/motivos-ajuste")).toString().contains(codigo));
    }

    @Test
    void niManualNiOtrosMetodosDeCosteoSePuedenElegir() throws Exception {
        parchar("/api/v1/configuracion-empresa", "{\"politicaSalida\":\"MANUAL\"}")
                .andExpect(status().is4xxClientError());
        parchar("/api/v1/configuracion-empresa", "{\"metodoCosto\":\"FIFO\"}").andExpect(status().is4xxClientError());
        assertEquals("PROMEDIO_PONDERADO",
                datos(consultar("/api/v1/configuracion-empresa")).get("metodoCosto").asText());
    }

    @Test
    void unaReglaDeMaximosDesactivadaSeVuelveACrearYElPuntoDeReordenSeVacia() throws Exception {
        String regla = "{\"productoId\":4104,\"bodegaId\":%d,\"unidadId\":%d,\"stockMinimo\":1,\"stockMaximo\":9,\"puntoReorden\":3}"
                .formatted(bodegaId, unidadId);
        long id = datos(enviar("/api/v1/maximos-minimos", regla).andExpect(status().isCreated())).get("id").asLong();
        enviar("/api/v1/maximos-minimos", regla).andExpect(status().isBadRequest());
        assertFalse(datos(parchar("/api/v1/maximos-minimos/" + id, "{\"limpiar\":[\"puntoReorden\"]}"))
                .hasNonNull("puntoReorden"));
        pedir(delete("/api/v1/maximos-minimos/" + id + "/desactivar"), "").andExpect(status().isNoContent());

        assertEquals(id, datos(enviar("/api/v1/maximos-minimos", regla).andExpect(status().isCreated()))
                .get("id").asLong());
    }

    @Test
    void elAuxiliarCuadraConLaValorizacionYNombraSusDocumentos() throws Exception {
        recibirEn(ubicacionId, 4105, 4, "", null).andExpect(status().isCreated());
        recibirEn(ubicacionId, 4105, 6, "", null).andExpect(status().isCreated());

        JsonNode auxiliar = datos(consultar("/api/v1/reportes/auxiliar-inventario?productoId=4105"));
        JsonNode valorizacion = datos(consultar("/api/v1/reportes/valorizacion-actual?productoId=4105")).get(0);

        assertEquals(0, valorizacion.get("costoTotal").decimalValue()
                .compareTo(auxiliar.get("saldoFinalValorPromedio").decimalValue()), auxiliar.toString());
        assertTrue(auxiliar.at("/movimientos/0/numeroDocumento").asText().startsWith("REC"), auxiliar.toString());
        assertEquals(ubicacionId, auxiliar.at("/movimientos/0/ubicacionId").asLong());
        assertTrue(datos(consultar("/api/v1/reportes/auxiliar-inventario?bodegaId=" + bodegaId))
                .get("totalElementos").asInt() > 0);
        assertEquals(1, datos(consultar("/api/v1/reportes/valorizacion-actual/paginada?productoId=4105&tamanio=1"))
                .get("totalElementos").asInt());
        assertEquals(bodegaId, datos(consultar("/api/v1/existencias/corte?productoId=4105&desglose=bodega&fecha="
                + java.time.LocalDate.now().plusDays(1))).at("/contenido/0/bodegaId").asLong());
    }

    @Test
    void laVentaReservaPorLineaUnaSolaVezYSeLibera() throws Exception {
        long contenedor = datos(recibirEn(ubicacionId, 4106, 10, "", null).andExpect(status().isCreated()))
                .at("/lineas/0/contenedorId").asLong();
        var peticion = new ReservarVentaRequest(9001L, bodegaId, null,
                List.of(new ReservarVentaRequest.Linea(1L, 4106L, unidadId, new BigDecimal("4"))));

        reservaVentas.reservar(empresaId, peticion);
        var repetida = reservaVentas.reservar(empresaId, peticion);

        assertEquals(1, repetida.reservas().size());
        assertEquals(contenedor, repetida.reservas().getFirst().contenedorId());
        var excesiva = new ReservarVentaRequest(9002L, bodegaId, null,
                List.of(new ReservarVentaRequest.Linea(1L, 4106L, unidadId, new BigDecimal("7"))));
        assertThrows(StockInsuficienteException.class, () -> reservaVentas.reservar(empresaId, excesiva));
        var distinta = new ReservarVentaRequest(9001L, bodegaId, null,
                List.of(new ReservarVentaRequest.Linea(1L, 4106L, unidadId, new BigDecimal("5"))));
        assertThrows(ReservaVentaException.class, () -> reservaVentas.reservar(empresaId, distinta));
        assertTrue(reservaVentas.liberar(empresaId, 9001L).reservas().isEmpty());
        assertEquals(1, reservaVentas.reservar(empresaId, excesiva).reservas().size());
    }

    @Test
    void elDespachoDeLaVentaConsumeSusReservas() throws Exception {
        recibirEn(ubicacionId, 4107, 5, "", null).andExpect(status().isCreated());
        reservaVentas.reservar(empresaId, new ReservarVentaRequest(9003L, bodegaId, null,
                List.of(new ReservarVentaRequest.Linea(1L, 4107L, unidadId, new BigDecimal("5")))));

        enviar("/api/v1/ventas-ajustes", ("{\"bodegaId\":%d,\"ventaId\":9003,\"lineas\":[{\"productoId\":4107,"
                + "\"unidadId\":%d,\"cantidad\":5,\"referenciaLineaId\":1}]}").formatted(bodegaId, unidadId))
                .andExpect(status().isCreated());

        assertEquals("CUMPLIDA", reservaVentas.consultar(empresaId, 9003L).reservas().getFirst().estado());
        assertThrows(ReservaVentaException.class, () -> reservaVentas.reservar(empresaId,
                new ReservarVentaRequest(9003L, bodegaId, null,
                        List.of(new ReservarVentaRequest.Linea(2L, 4107L, unidadId, BigDecimal.ONE)))));
    }
}
