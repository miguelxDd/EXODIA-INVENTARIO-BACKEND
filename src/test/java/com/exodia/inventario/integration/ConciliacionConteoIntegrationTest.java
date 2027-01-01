package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@Tag("integration")
class ConciliacionConteoIntegrationTest extends EscenarioLotesIntegrationTest {

    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        prepararEscenario("CQ");
        autenticarAdministrador(empresaId);
    }

    private JsonNode conciliar() throws Exception {
        return enviar(get("/api/v1/conciliacion"), null, 200);
    }

    private void alterarKardex(int cantidad, long operacion) {
        jdbc.execute("ALTER TABLE inv_operaciones DISABLE TRIGGER inv_operaciones_solo_insercion");
        jdbc.update("UPDATE inv_operaciones SET cantidad = ? WHERE id = ?", cantidad, operacion);
        jdbc.execute("ALTER TABLE inv_operaciones ENABLE TRIGGER inv_operaciones_solo_insercion");
    }

    private long eventos() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM inv_eventos_outbox WHERE empresa_id = ? "
                + "AND event_type = 'inventario.conciliacion.diferencia'", Long.class, empresaId);
    }

    @Test
    void cuadraTrasLosFlujosYDetectaUnaAlteracionDirecta() throws Exception {
        long producto = siguienteProducto();
        long contenedor = recepcionarLote(producto, ubicacionId, 10, "K" + producto, LocalDate.now().plusDays(80))
                .path("contenedorId").asLong();
        enviar(post("/api/v1/ventas-ajustes"), """
                {"bodegaId":%d,"ventaId":%d,"lineas":[{"productoId":%d,"unidadId":%d,"cantidad":3}]}"""
                .formatted(bodegaId, siguienteVenta(), producto, unidadId), 201);
        JsonNode otra = enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId":%d,"codigo":"M%d","nombre":"Otra","tipoUbicacion":"GENERAL"}"""
                .formatted(bodegaId, producto), 201);
        enviar(post("/api/v1/movimientos/contenedores/{id}/mover", contenedor),
                "{\"ubicacionDestinoId\":%d}".formatted(otra.path("id").asLong()), 200);

        JsonNode limpio = conciliar();
        assertTrue(limpio.path("cuadra").asBoolean(), limpio.toString());
        assertEquals(10, limpio.path("reglas").size());
        long antes = eventos();
        enviar(post("/api/v1/conciliacion/ejecuciones"), null, 200);
        assertEquals(antes, eventos());

        long operacion = jdbc.queryForObject("SELECT id FROM inv_operaciones WHERE contenedor_id = ? "
                + "AND tipo_referencia = 'RECEPCION'", Long.class, contenedor);
        alterarKardex(2, operacion);
        try {
            JsonNode roto = enviar(post("/api/v1/conciliacion/ejecuciones"), null, 200);
            assertTrue(!roto.path("cuadra").asBoolean());
            String reglas = roto.path("diferencias").toString();
            assertTrue(reglas.contains("SALDO_NEGATIVO"), reglas);
            assertTrue(reglas.contains("DOCUMENTO_DISTINTO_DEL_KARDEX"), reglas);
            assertTrue(reglas.contains("UBICACION_DISTINTA_DEL_KARDEX"), reglas);
            assertEquals(antes + 1, eventos());
        } finally {
            alterarKardex(10, operacion);
        }

        jdbc.update("UPDATE inv_contenedores SET numero_lote = 'OTRO' WHERE id = ?", contenedor);
        try {
            assertTrue(conciliar().path("diferencias").toString().contains("LOTE_INCOHERENTE"));
        } finally {
            jdbc.update("UPDATE inv_contenedores SET numero_lote = ? WHERE id = ?", "K" + producto, contenedor);
        }
        assertTrue(conciliar().path("cuadra").asBoolean());
    }

    @Test
    void conteoCiegoPorAlcanceNoMuestraLoEsperadoYLoApruebaOtraPersona() throws Exception {
        long producto = siguienteProducto();
        long ubicacion = enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId":%d,"codigo":"CT%d","nombre":"Conteo","tipoUbicacion":"GENERAL"}"""
                .formatted(bodegaId, producto), 201).path("id").asLong();
        long contenedor = recepcionarLote(producto, ubicacion, 6, null, null).path("contenedorId").asLong();

        JsonNode conteo = enviar(post("/api/v1/conteos/por-alcance"),
                "{\"tipo\":\"UBICACION\",\"id\":%d}".formatted(ubicacion), 201);
        long id = conteo.path("id").asLong();
        assertEquals(1, conteo.path("lineas").size());
        assertTrue(conteo.at("/lineas/0/cantidadSistema").isMissingNode() || conteo.at("/lineas/0/cantidadSistema").isNull());

        cuerpoDe(patch("/api/v1/conteos/{id}/aplicar", id), "{}", 400);
        JsonNode contada = enviar(post("/api/v1/conteos/{id}/lineas", id),
                "{\"contenedorId\":%d,\"cantidadContada\":5}".formatted(contenedor), 200);
        assertTrue(contada.at("/lineas/0/diferencia").isMissingNode() || contada.at("/lineas/0/diferencia").isNull());
        cuerpoDe(patch("/api/v1/conteos/{id}/aplicar", id), "{}", 409);

        String aprobador = "p".repeat(43);
        autenticarAprobador(aprobador);
        var respuesta = mockMvc.perform(patch("/api/v1/conteos/{id}/aplicar", id)
                .header("Authorization", "Bearer " + aprobador)).andReturn().getResponse();
        assertEquals(200, respuesta.getStatus(), respuesta.getContentAsString());
        assertDecimal(5, consultar("tipo", "CONTENEDOR", contenedor).at("/totales/saldo"));
    }

    @Test
    void elAdministradorDelSistemaExentoAplicaElConteoQueHizo() throws Exception {
        long producto = siguienteProducto();
        long ubicacion = enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId":%d,"codigo":"CT%d","nombre":"Conteo","tipoUbicacion":"GENERAL"}"""
                .formatted(bodegaId, producto), 201).path("id").asLong();
        long contenedor = recepcionarLote(producto, ubicacion, 6, null, null).path("contenedorId").asLong();

        JsonNode conteo = enviar(post("/api/v1/conteos/por-alcance"),
                "{\"tipo\":\"UBICACION\",\"id\":%d}".formatted(ubicacion), 201);
        long id = conteo.path("id").asLong();
        assertEquals(1, conteo.path("lineas").size());
        assertTrue(conteo.at("/lineas/0/cantidadSistema").isMissingNode() || conteo.at("/lineas/0/cantidadSistema").isNull());

        cuerpoDe(patch("/api/v1/conteos/{id}/aplicar", id), "{}", 400);
        JsonNode contada = enviar(post("/api/v1/conteos/{id}/lineas", id),
                "{\"contenedorId\":%d,\"cantidadContada\":5}".formatted(contenedor), 200);
        assertTrue(contada.at("/lineas/0/diferencia").isMissingNode() || contada.at("/lineas/0/diferencia").isNull());
        cuerpoDe(patch("/api/v1/conteos/{id}/aplicar", id), "{}", 409);

        String exento = "z".repeat(43);
        autenticarAprobador(exento);
        var base = accesos.consultar(exento).orElseThrow();
        org.mockito.Mockito.when(accesos.consultar(exento)).thenReturn(java.util.Optional.of(
                com.exodia.sesion.prueba.SesionesDePrueba.exenta(com.exodia.sesion.prueba.SesionesDePrueba.conModulos(1L,
                        base.empresaId(), java.util.List.of("inventario"), java.time.Instant.now().plusSeconds(600),
                        base.codigoEmpresa(), base.nombreEmpresa(), true))));
        var respuesta = mockMvc.perform(patch("/api/v1/conteos/{id}/aplicar", id)
                .header("Authorization", "Bearer " + exento)).andReturn().getResponse();
        assertEquals(200, respuesta.getStatus(), respuesta.getContentAsString());
        assertTrue(respuesta.getContentAsString().contains("sin segunda firma"));
        assertDecimal(5, consultar("tipo", "CONTENEDOR", contenedor).at("/totales/saldo"));
    }
}
