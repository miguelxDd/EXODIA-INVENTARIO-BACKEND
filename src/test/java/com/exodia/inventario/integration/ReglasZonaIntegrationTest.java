package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class ReglasZonaIntegrationTest extends AlmacenIntegrationBase {

    @Autowired
    private JdbcTemplate jdbc;

    private long producto;

    @BeforeEach
    void preparar() {
        prepararEscenario("RZO");
        autenticarAdministrador(empresaId);
        producto = ThreadLocalRandom.current().nextLong(1_000_000, 9_000_000);
    }

    private List<Long> vendibles() throws Exception {
        var ids = new ArrayList<Long>();
        datos(consultar("/api/v1/inventario/stock/disponible-fefo?productoId={p}&bodegaId={b}", producto, bodegaId)
                .andExpect(status().isOk())).forEach(n -> ids.add(n.path("contenedorId").asLong()));
        return ids;
    }

    private void reservar(long contenedor, int esperado) throws Exception {
        enviar("/api/v1/reservas", "{\"contenedorId\":%d,\"cantidadReservada\":1,\"tipoReferencia\":\"VENTA\",\"referenciaId\":1}".formatted(contenedor))
                .andExpect(status().is(esperado));
    }

    private org.springframework.test.web.servlet.ResultActions mover(long contenedor, long destino, String motivo, int esperado) throws Exception {
        return enviar("/api/v1/movimientos/contenedores/{id}/mover", "{\"ubicacionDestinoId\":%d%s}"
                .formatted(destino, motivo == null ? "" : ",\"comentarios\":\"" + motivo + "\""), contenedor)
                .andExpect(status().is(esperado));
    }

    private long picking(int cantidad) throws Exception {
        JsonNode orden = datos(enviar("/api/v1/picking", """
                {"bodegaId":%d,"tipoPicking":"GENERAL","lineas":[{"productoId":%d,"unidadId":%d,"cantidadSolicitada":%d}]}
                """.formatted(bodegaId, producto, unidadId, cantidad)).andExpect(status().isCreated()));
        return orden.path("id").asLong();
    }

    private BigDecimal existencia(long contenedor) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(cantidad), 0) FROM inv_operaciones WHERE activo AND contenedor_id = ?",
                BigDecimal.class, contenedor);
    }

    @Test
    void lasZonasRetenidasNiSeVendenNiSeReservan() throws Exception {
        long libre = contenedorEn(ubicacionId, producto, 5);
        for (String zona : List.of("CUARENTENA", "MERMA", "DEVOLUCIONES", "RECIBO")) {
            long retenido = contenedorEn(zona(zona), producto, 5);
            reservar(retenido, 422);
            assertEquals(List.of(libre), vendibles(), zona);
        }
        reservar(libre, 201);
        JsonNode totales = datos(consultar("/api/v1/existencias/alcance?tipo=PRODUCTO&id={p}", producto)
                .andExpect(status().isOk())).path("totales");
        assertEquals(20, totales.path("noDisponible").asDouble(), totales.toString());
    }

    @Test
    void sinZonaNiConfiguracionTodoSeComportaIgual() throws Exception {
        long contenedor = contenedorEn(ubicacionId, producto, 5);
        assertEquals(List.of(contenedor), vendibles());
        reservar(contenedor, 201);
    }

    @Test
    void permiteReservaSeHaceCumplir() throws Exception {
        long sinReserva = ubicacion("\"permiteReserva\":false");
        reservar(contenedorEn(sinReserva, producto, 5), 422);
    }

    @Test
    void elPickingPrefiereLaZonaDePickingEntreIgualesYLaEmpresaPuedeAnteponerla() throws Exception {
        long general = contenedorEn(ubicacionId, producto, 5);
        long surtido = contenedorEn(zona("PICKING"), producto, 5);

        pedir(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/picking/{id}/ejecutar", picking(5)), null).andExpect(status().isOk());

        assertEquals(0, existencia(surtido).signum());
        assertEquals(5, existencia(general).intValue());
    }

    @Test
    void entrarOSalirDeCuarentenaExigeMotivo() throws Exception {
        long cuarentena = zona("CUARENTENA");
        recibirEn(cuarentena, producto, 2, "", null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigoError").value("INV-044"));
        long contenedor = contenedorEn(ubicacionId, producto, 3);
        mover(contenedor, cuarentena, null, 422).andExpect(jsonPath("$.errores[0].campo").value("comentarios"));
        mover(contenedor, cuarentena, "Revisar empaque", 200);
        mover(contenedor, ubicacionId, null, 422);
        parchar("/api/v1/ubicaciones/{id}", "{\"tipoZona\":\"GENERAL\"}", cuarentena)
                .andExpect(status().isConflict());
        mover(contenedor, ubicacionId, "Liberado", 200);
    }

    @Test
    void elStockDeUnLoteEnCuarentenaSoloVaDondeSeAdmite() throws Exception {
        long contenedor = datos(recibirEn(ubicacionId, producto, 3, ",\"numeroLote\":\"LQ-1\"", null)
                .andExpect(status().isCreated())).at("/lineas/0/contenedorId").asLong();
        jdbc.update("UPDATE inv_lotes SET estado = 'CUARENTENA' WHERE id = (SELECT lote_id FROM inv_contenedores WHERE id = ?)",
                contenedor);
        mover(contenedor, ubicacion(""), "Cambio", 422)
                .andExpect(jsonPath("$.errores[0].campo").value("ubicacionDestinoId"));
        mover(contenedor, ubicacion("\"permiteCuarentena\":true"), "Cambio", 200);
    }

    @Test
    void laCapacidadDeLaUbicacionSeHaceCumplir() throws Exception {
        long justa = ubicacion("\"maximoContenedores\":1");
        contenedorEn(justa, producto, 1);
        recibirEn(justa, producto, 1, "", null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigoError").value("INV-045"));
        long otro = contenedorEn(ubicacionId, producto, 1);
        mover(otro, justa, null, 422).andExpect(jsonPath("$.errores[0].campo").value("ubicacionDestinoId"));
        mover(otro, ubicacionId, null, 400).andExpect(jsonPath("$.codigoError").value("INV-004"))
                .andExpect(jsonPath("$.errores[0].campo").value("ubicacionDestinoId"));
        enviar("/api/v1/reservas", "{\"contenedorId\":%d,\"cantidadReservada\":1,\"tipoReferencia\":\"VENTA\",\"referenciaId\":1}"
                .formatted(otro)).andExpect(status().is2xxSuccessful());
        mover(otro, ubicacion(""), null, 400).andExpect(jsonPath("$.errores[0].campo").value("contenedorId"));
    }

    @Test
    void laRecepcionSinUbicacionUsaLaDeRecibo() throws Exception {
        long recibo = zona("RECIBO");
        JsonNode recepcion = datos(recibirEn(0, producto, 2, "", null).andExpect(status().isCreated()));
        long efectiva = datos(consultar("/api/v1/config-almacen/bodegas/{id}/ubicaciones-defecto", bodegaId))
                .at("/recibo/efectivaId").asLong();
        assertEquals(efectiva, jdbc.queryForObject("SELECT ubicacion_id FROM inv_contenedores WHERE id = ?",
                Long.class, recepcion.at("/lineas/0/contenedorId").asLong()));
        org.junit.jupiter.api.Assertions.assertTrue(efectiva <= recibo);
    }
}
