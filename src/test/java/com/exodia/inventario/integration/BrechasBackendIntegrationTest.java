package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.ReservaVentaService;
import com.exodia.inventario.exception.InventarioException;
import com.exodia.inventario.exception.ReservaVentaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.ReservarPedidoRequest;
import com.exodia.inventario.interfaz.dto.request.ReservarVentaRequest;
import com.exodia.inventario.interfaz.dto.request.TraspasarReservaRequest;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired private com.exodia.inventario.repository.costeo.LibroCostoRepository libro;

    @BeforeEach
    void preparar() throws Exception {
        prepararEscenario("BRE");
        autenticarAdministrador(empresaId);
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
        JsonNode valorizacion = datos(consultar("/api/v1/reportes/valorizacion-actual/paginada?productoId=4105"))
                .at("/contenido/0");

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

    @Test
    void laReservaRespetaElLotePedidoYElDespachoConsumeEsaReserva() throws Exception {
        recibirLote(4108, "A-4108", 30, 5);
        long pedido = recibirLote(4108, "B-4108", 90, 5);
        var linea = new ReservarVentaRequest.Linea(1L, 4108L, unidadId, new BigDecimal("3"), null, null, "B-4108");
        var peticion = new ReservarVentaRequest(9010L, bodegaId, null, List.of(linea));

        assertEquals(pedido, reservaVentas.reservar(empresaId, peticion).reservas().getFirst().contenedorId());
        assertEquals(1, reservaVentas.reservar(empresaId, peticion).reservas().size());
        for (var otra : List.of(new ReservarVentaRequest.Linea(1L, 4108L, unidadId, new BigDecimal("3"), null, null, "A-4108"),
                new ReservarVentaRequest.Linea(1L, 4108L, unidadId, new BigDecimal("3")),
                new ReservarVentaRequest.Linea(1L, 4108L, unidadId, new BigDecimal("3"), pedido, null, "B-4108"))) {
            var error = assertThrows(ReservaVentaException.class, () -> reservaVentas.reservar(empresaId,
                    new ReservarVentaRequest(9010L, bodegaId, null, List.of(otra))));
            assertEquals("INV-051", error.getCodigoError());
        }

        enviar("/api/v1/ventas-ajustes", ("{\"bodegaId\":%d,\"ventaId\":9010,\"lineas\":[{\"productoId\":4108,"
                + "\"unidadId\":%d,\"cantidad\":3,\"referenciaLineaId\":1,\"numeroLote\":\"B-4108\"}]}")
                .formatted(bodegaId, unidadId)).andExpect(status().isCreated());

        var consumida = reservaVentas.consultar(empresaId, 9010L).reservas();
        assertEquals(1, consumida.size());
        assertEquals("CUMPLIDA", consumida.getFirst().estado());
        assertEquals(pedido, consumida.getFirst().contenedorId());
    }

    @Test
    void laReservaAdmiteUnContenedorYRechazaLoQueNoSirve() throws Exception {
        recibirLote(4109, "A-4109", 30, 5);
        long elegido = recibirLote(4109, "B-4109", 90, 5);
        long ajeno = recibirLote(4110, "C-4110", 90, 5);
        var conContenedor = new ReservarVentaRequest.Linea(1L, 4109L, unidadId, new BigDecimal("2"), elegido, null, null);

        assertEquals(elegido, reservaVentas.reservar(empresaId,
                new ReservarVentaRequest(9011L, bodegaId, null, List.of(conContenedor)))
                .reservas().getFirst().contenedorId());

        var deOtroProducto = new ReservarVentaRequest.Linea(1L, 4109L, unidadId, BigDecimal.ONE, ajeno, null, null);
        var loteDeOtroProducto = new ReservarVentaRequest.Linea(1L, 4109L, unidadId, BigDecimal.ONE, null, null, "C-4110");
        var sinSaldo = new ReservarVentaRequest.Linea(1L, 4109L, unidadId, new BigDecimal("4"), elegido, null, null);
        for (var mala : List.of(deOtroProducto, loteDeOtroProducto, sinSaldo)) {
            assertThrows(InventarioException.class, () -> reservaVentas.reservar(empresaId,
                    new ReservarVentaRequest(9012L, bodegaId, null, List.of(mala))));
        }
        long otraBodega = datos(enviar("/api/v1/bodegas", "{\"codigo\":\"" + codigo("BL") + "\",\"nombre\":\"Otra\"}")
                .andExpect(status().isCreated())).get("id").asLong();
        for (var mala : List.of(new ReservarVentaRequest.Linea(1L, 4109L, unidadId, BigDecimal.ONE, null, null, "A-4109"),
                conContenedor)) {
            assertThrows(InventarioException.class, () -> reservaVentas.reservar(empresaId,
                    new ReservarVentaRequest(9013L, otraBodega, null, List.of(mala))));
        }
    }

    @Test
    void loApartadoParaUnPedidoPasaALaVentaSinSoltarse() throws Exception {
        recibirLote(4131L, "P-4131", 90, 10);
        var apartado = reservaVentas.reservarPedido(empresaId, new ReservarPedidoRequest(9031L, bodegaId, null,
                List.of(new ReservarVentaRequest.Linea(5L, 4131L, unidadId, new BigDecimal("8"))), null));
        assertEquals(1, apartado.reservas().size());
        assertTrue(reservaVentas.consultar(empresaId, 9031L).reservas().isEmpty());

        var traspaso = new TraspasarReservaRequest(9032L, bodegaId, null, List.of(
                new TraspasarReservaRequest.Linea(5L, 77L, 4131L, unidadId, new BigDecimal("8"), null, null)));
        assertEquals(1, reservaVentas.traspasar(empresaId, 9031L, traspaso).reservas().size());
        assertEquals(1, reservaVentas.traspasar(empresaId, 9031L, traspaso).reservas().size());
        assertTrue(reservaVentas.consultarPedido(empresaId, 9031L).reservas().isEmpty());
        // Sigue apartado y la venta lo reconoce como suyo: repetir la línea no aparta otra vez.
        assertThrows(StockInsuficienteException.class, () -> reservaVentas.reservar(empresaId,
                new ReservarVentaRequest(9033L, bodegaId, null,
                        List.of(new ReservarVentaRequest.Linea(1L, 4131L, unidadId, new BigDecimal("3"))))));
        assertEquals(1, reservaVentas.reservar(empresaId, new ReservarVentaRequest(9032L, bodegaId, null,
                List.of(new ReservarVentaRequest.Linea(77L, 4131L, unidadId, new BigDecimal("8"))))).reservas().size());

        reservaVentas.reservarPedido(empresaId, new ReservarPedidoRequest(9034L, bodegaId, null,
                List.of(new ReservarVentaRequest.Linea(6L, 4131L, unidadId, new BigDecimal("2"))), null));
        var reemplazo = new ReservarPedidoRequest(9034L, bodegaId, null,
                List.of(new ReservarVentaRequest.Linea(6L, 4131L, unidadId, BigDecimal.ONE)), true);
        assertEquals(0, BigDecimal.ONE.compareTo(
                reservaVentas.reservarPedido(empresaId, reemplazo).reservas().getFirst().cantidadReservada()));

        // Una entrega parcial parte la reserva: lo demás sigue siendo del pedido.
        var parcial = new TraspasarReservaRequest(9035L, bodegaId, null, List.of(
                new TraspasarReservaRequest.Linea(6L, 61L, 4131L, unidadId, new BigDecimal("0.4"), null, null)));
        assertEquals(0, new BigDecimal("0.4").compareTo(
                reservaVentas.traspasar(empresaId, 9034L, parcial).reservas().getFirst().cantidadReservada()));
        assertEquals(0, new BigDecimal("0.6").compareTo(
                reservaVentas.consultarPedido(empresaId, 9034L).reservas().getFirst().cantidadReservada()));
        assertTrue(reservaVentas.liberarPedido(empresaId, 9034L).reservas().isEmpty());
    }

    private long recibirLote(long producto, String lote, int dias, int cantidad) throws Exception {
        return datos(recibirEn(ubicacionId, producto, cantidad, ",\"numeroLote\":\"" + lote
                + "\",\"fechaVencimiento\":\"" + java.time.LocalDate.now().plusDays(dias) + "\"", null)
                .andExpect(status().isCreated())).at("/lineas/0/contenedorId").asLong();
    }

    @Test
    void elKardexNombraLosDocumentosYElAuxiliarTotalizaEnUnidadBase() throws Exception {
        long contenedor = datos(recibirEn(ubicacionId, 4111, 8, "", null).andExpect(status().isCreated()))
                .at("/lineas/0/contenedorId").asLong();
        long destino = ubicacion("");
        enviar("/api/v1/movimientos/contenedores/{id}/mover", "{\"ubicacionDestinoId\":" + destino + "}", contenedor)
                .andExpect(status().is2xxSuccessful());
        enviar("/api/v1/ventas-ajustes", ("{\"bodegaId\":%d,\"ventaId\":9020,\"comentarios\":\"VE-000077\","
                + "\"lineas\":[{\"productoId\":4111,\"unidadId\":%d,\"cantidad\":3}]}").formatted(bodegaId, unidadId))
                .andExpect(status().isCreated());

        JsonNode kardex = datos(consultar("/api/v1/inventario/kardex?productoId=4111")).get("contenido");
        for (JsonNode fila : kardex) {
            assertTrue(fila.hasNonNull("numeroDocumento"), fila.toString());
            assertFalse(fila.path("comentarios").asText().contains("9020"), fila.toString());
        }
        assertTrue(kardex.toString().contains("Venta facturada VE-000077"), kardex.toString());

        JsonNode auxiliar = datos(consultar("/api/v1/reportes/auxiliar-inventario?productoId=4111"));
        assertEquals(5, auxiliar.get("saldoFinalCantidadBase").asInt());
        assertEquals(auxiliar.get("saldoFinalCantidadBase").asInt(),
                auxiliar.get("totalEntradasBase").asInt() - auxiliar.get("totalSalidasBase").asInt());
        assertEquals(unidadId, auxiliar.at("/movimientos/0/unidadBaseId").asLong());
    }

    @Test
    void laPaginaDeAuxiliaresSumaEnUnidadBaseYNoOmiteUnSaldo() throws Exception {
        recibirEn(ubicacionId, 4112, 6, "", null).andExpect(status().isCreated());
        String manana = java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC).plusDays(1).toString();

        // Sin movimientos en el periodo, el producto sigue porque tiene saldo.
        JsonNode pagina = datos(consultar("/api/v1/reportes/auxiliar-inventario?tamanio=200&bodegaId=" + bodegaId
                + "&fechaDesde={desde}", manana));

        assertTrue(pagina.get("contenido").findValuesAsText("productoId").contains("4112"), pagina.toString());
        assertEquals(1, libro.productos(empresaId, java.util.Set.of(bodegaId), null, null, 500, 0).stream()
                .filter(p -> p == 4112L).count());
    }

    @Test
    void elCuadreSeLeeConTildes() throws Exception {
        String cuadre = datos(consultar("/api/v1/conciliacion")).toString();

        assertTrue(cuadre.contains("Ningún contenedor") && cuadre.contains("número"), cuadre);
        assertFalse(cuadre.matches("(?s).*\\b(Ningun|numero|ubicacion|esta)\\b.*"), cuadre);
    }

    @Test
    void laConversionQueFaltaNombraLasUnidades() throws Exception {
        long contenedor = datos(recibirEn(ubicacionId, 4117, 3, "", null).andExpect(status().isCreated()))
                .at("/lineas/0/contenedorId").asLong();
        long sinRegla = jdbc.queryForObject("INSERT INTO inv_unidades (empresa_id, codigo, nombre, abreviatura) "
                + "SELECT empresa_id, 'SIN-REGLA', 'Sin regla', 'SR' FROM inv_unidades WHERE id = ? RETURNING id",
                Long.class, unidadId);
        String respuesta = enviar("/api/v1/inventario/conversiones",
                "{\"contenedorId\":%d,\"unidadDestinoId\":%d,\"cantidadOrigen\":1}".formatted(contenedor, sinRegla))
                .andExpect(status().isNotFound()).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String nombre = jdbc.queryForObject("SELECT nombre || ' (' || codigo || ')' FROM inv_unidades WHERE id = ?",
                String.class, unidadId);

        assertTrue(respuesta.contains("INV-006") && respuesta.contains(nombre), respuesta);
    }

    @Test
    void elStandbyDeUnaBodegaNoSeVacia() throws Exception {
        String respuesta = parchar("/api/v1/bodegas/{id}", "{\"nombre\":\"Otra\",\"limpiar\":[\"ubicacionStandbyId\"]}", bodegaId)
                .andExpect(status().isBadRequest()).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        assertTrue(respuesta.contains("necesita una ubicación de standby"), respuesta);
        assertNotEquals("Otra", jdbc.queryForObject("SELECT nombre FROM inv_bodegas WHERE id = ?", String.class, bodegaId));
    }

    @Test
    void lasCoordenadasDeUnaBodegaSeVacianJuntas() throws Exception {
        parchar("/api/v1/bodegas/{id}", "{\"latitud\":13.69,\"longitud\":-89.19}", bodegaId).andExpect(status().isOk());

        parchar("/api/v1/bodegas/{id}", "{\"limpiar\":[\"latitud\"]}", bodegaId).andExpect(status().isBadRequest());
        parchar("/api/v1/bodegas/{id}", "{\"limpiar\":[\"codigo\"]}", bodegaId).andExpect(status().isBadRequest());
        parchar("/api/v1/bodegas/{id}", "{\"limpiar\":[\"latitud\",\"longitud\"]}", bodegaId)
                .andExpect(status().isOk());

        assertEquals(0, jdbc.queryForObject(
                "SELECT count(*) FROM inv_bodegas WHERE id = ? AND (latitud IS NOT NULL OR longitud IS NOT NULL)",
                Integer.class, bodegaId));
    }

    @Test
    void laRecepcionGuardaElPaisDeOrigenPorSuCodigo() throws Exception {
        JsonNode linea = datos(recibirEn(ubicacionId, 4113, 2, ",\"paisOrigenCodigo\":\"SV\",\"origenId\":5", null)
                .andExpect(status().isCreated())).at("/lineas/0");

        assertEquals("SV", linea.get("paisOrigenCodigo").asText());
        assertEquals(5, linea.get("origenId").asInt());
        recibirEn(ubicacionId, 4113, 2, ",\"paisOrigenCodigo\":\"sv\"", null).andExpect(status().isBadRequest());
    }

    @Test
    void cadaMovimientoYSuDocumentoDicenQuienLosRegistro() throws Exception {
        JsonNode recepcion = datos(recibirEn(ubicacionId, 4114, 6, "", null).andExpect(status().isCreated()));
        long usuario = recepcion.get("creadoPor").asLong();
        assertTrue(usuario > 0, recepcion.toString());
        long contenedor = recepcion.at("/lineas/0/contenedorId").asLong();

        JsonNode venta = datos(enviar("/api/v1/ventas-ajustes", ("{\"bodegaId\":%d,\"ventaId\":9030,"
                + "\"lineas\":[{\"productoId\":4114,\"unidadId\":%d,\"cantidad\":2}]}")
                .formatted(bodegaId, unidadId)).andExpect(status().isCreated()));
        assertEquals(usuario, venta.get("creadoPor").asLong(), venta.toString());

        for (JsonNode fila : datos(consultar("/api/v1/inventario/kardex?productoId=4114")).get("contenido")) {
            assertEquals(usuario, fila.path("creadoPor").asLong(), fila.toString());
        }
        JsonNode auxiliar = datos(consultar("/api/v1/reportes/auxiliar-inventario?productoId=4114"));
        assertEquals(usuario, auxiliar.at("/movimientos/0/creadoPor").asLong(), auxiliar.toString());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM inv_operaciones WHERE contenedor_id = ? "
                + "AND creado_por IS DISTINCT FROM ?", Integer.class, contenedor, usuario));
    }

    @Test
    void losContenedoresDeUnLoteTraenSuSscc() throws Exception {
        long contenedor = recibirLote(4115, "L-SSCC", 90, 4);
        jdbc.update("UPDATE inv_contenedores SET sscc = '000000000000000017' WHERE id = ?", contenedor);
        long lote = jdbc.queryForObject("SELECT lote_id FROM inv_contenedores WHERE id = ?", Long.class, contenedor);

        JsonNode fila = datos(consultar("/api/v1/lotes/{id}/contenedores", lote)).at("/contenido/0");

        assertEquals("000000000000000017", fila.path("sscc").asText(), fila.toString());
    }

    @Test
    void elKardexYLaSalidaTraenLaRutaAunqueLaUbicacionEsteInactiva() throws Exception {
        long vacia = ubicacion("");
        recibirEn(vacia, 4116, 3, "", null).andExpect(status().isCreated());
        enviar("/api/v1/ventas-ajustes", ("{\"bodegaId\":%d,\"ventaId\":9040,"
                + "\"lineas\":[{\"productoId\":4116,\"unidadId\":%d,\"cantidad\":3}]}").formatted(bodegaId, unidadId))
                .andExpect(status().isCreated());
        jdbc.update("UPDATE inv_ubicaciones SET activo = false WHERE id = ?", vacia);
        String codigoUbicacion = jdbc.queryForObject("SELECT codigo FROM inv_ubicaciones WHERE id = ?",
                String.class, vacia);

        JsonNode fila = datos(consultar("/api/v1/inventario/kardex?productoId=4116")).at("/contenido/0");
        JsonNode salida = datos(consultar("/api/v1/ventas-ajustes/salidas/{venta}", 9040))
                .at("/lineas/0/contenedores/0");

        for (JsonNode conUbicacion : new JsonNode[]{fila, salida}) {
            var ruta = conUbicacion.get("ubicacionRuta");
            assertEquals(codigoUbicacion, ruta.get(ruta.size() - 1).get("codigo").asText(), conUbicacion.toString());
        }
    }
}
