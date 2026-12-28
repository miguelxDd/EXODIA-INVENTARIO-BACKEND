package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class ExistenciasPorLoteIntegrationTest extends EscenarioLotesIntegrationTest {

    private static final String RUTA = "/api/v1/inventario/stock/por-lote";

    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        prepararEscenario("PL");
        autenticarAdministrador(empresaId);
    }

    private JsonNode porLote(long producto, String... parametros) throws Exception {
        var peticion = get(RUTA).param("productoId", Long.toString(producto));
        for (int i = 0; i < parametros.length; i += 2) peticion.param(parametros[i], parametros[i + 1]);
        return enviar(peticion, null, 200);
    }

    private static LocalDate hoy() {
        return LocalDate.now(ZoneId.of("America/El_Salvador"));
    }

    private void vencer(JsonNode linea, LocalDate fecha) {
        long contenedor = linea.path("contenedorId").asLong();
        jdbc.update("UPDATE inv_lotes SET fecha_vencimiento = ? WHERE id = "
                + "(SELECT lote_id FROM inv_contenedores WHERE id = ?)", fecha, contenedor);
        jdbc.update("UPDATE inv_contenedores SET fecha_vencimiento = ? WHERE id = ?", fecha, contenedor);
    }

    private void reservar(long contenedor, int cantidad) throws Exception {
        enviar(post("/api/v1/reservas"), """
                {"contenedorId":%d,"cantidadReservada":%d,"tipoReferencia":"VENTA","referenciaId":%d}"""
                .formatted(contenedor, cantidad, siguienteVenta()), 201);
    }

    @Test
    void estadosPorFechaConDiasDeAvisoYSusTotales() throws Exception {
        long producto = siguienteProducto();
        vencer(recepcionarLote(producto, ubicacionId, 1, "V" + producto, hoy().plusDays(5)), hoy().minusDays(1));
        recepcionarLote(producto, ubicacionId, 2, "H" + producto, hoy());
        recepcionarLote(producto, ubicacionId, 3, "P" + producto, hoy().plusDays(30));
        recepcionarLote(producto, ubicacionId, 4, "G" + producto, hoy().plusDays(31));
        recepcionarLote(producto, ubicacionId, 5, "S" + producto, null);

        // Sin diasAviso manda el de la empresa.
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/v1/configuracion-empresa")
                        .header("Authorization", AUTORIZACION)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"diasAlertaVencimiento\":30}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        JsonNode todos = porLote(producto);
        String[] estados = {"VENCIDO", "POR_VENCER", "POR_VENCER", "VIGENTE", "SIN_VENCIMIENTO"};
        int[] saldos = {1, 2, 3, 4, 5};
        for (int i = 0; i < estados.length; i++) {
            JsonNode fila = todos.at("/lotes/contenido/" + i);
            assertEquals(estados[i], fila.path("estado").asText(), todos.toString());
            assertDecimal(saldos[i], fila.path("saldo"));
        }
        assertEquals(-1, todos.at("/lotes/contenido/0/diasParaVencer").asInt());
        assertDecimal(0, todos.at("/lotes/contenido/0/disponible"));
        assertDecimal(2, todos.at("/lotes/contenido/1/disponible"));
        assertTrue(!todos.at("/lotes/contenido/4").hasNonNull("diasParaVencer"));
        assertTrue(!todos.at("/lotes/contenido/0/bodegaNombre").asText().isBlank());
        assertEquals(1, todos.path("totales").size());
        assertDecimal(15, todos.at("/totales/0/saldo"));
        assertDecimal(30, todos.at("/totales/0/valor"));

        assertEquals(2, porLote(producto, "estado", "POR_VENCER").at("/lotes/totalElementos").asInt());
        assertEquals(3, porLote(producto, "estado", "POR_VENCER", "diasAviso", "31")
                .at("/lotes/totalElementos").asInt());
        assertEquals(1, porLote(producto, "estado", "VENCIDO").at("/lotes/totalElementos").asInt());
        assertEquals(1, porLote(producto, "estado", "VIGENTE").at("/lotes/totalElementos").asInt());
        assertEquals(1, porLote(producto, "estado", "SIN_VENCIMIENTO").at("/lotes/totalElementos").asInt());
        assertEquals(1, porLote(producto, "numeroLote", "g" + producto).at("/lotes/totalElementos").asInt());

        JsonNode pagina = porLote(producto, "tamanio", "2", "pagina", "1");
        assertEquals(2, pagina.at("/lotes/contenido").size());
        assertEquals(5, pagina.at("/lotes/totalElementos").asInt());
        assertEquals(3, pagina.at("/lotes/totalPaginas").asInt());
        assertEquals("P" + producto, pagina.at("/lotes/contenido/0/numeroLote").asText());
        assertDecimal(15, pagina.at("/totales/0/saldo"));
        JsonNode fuera = porLote(producto, "pagina", "9");
        assertEquals(0, fuera.at("/lotes/contenido").size());
        assertEquals(5, fuera.at("/lotes/totalElementos").asInt());
    }

    @Test
    void unaFilaPorBodegaConReservadoYContenedoresConSuRuta() throws Exception {
        long producto = siguienteProducto();
        String lote = "B" + producto;
        JsonNode primera = recepcionarLote(producto, ubicacionId, 8, lote, hoy().plusDays(90));
        recepcionarLote(producto, ubicacionId, 2, lote, hoy().plusDays(90));
        long otra = enviar(post("/api/v1/bodegas"), """
                {"codigo":"PL%d","nombre":"Segunda"}""".formatted(producto), 201).path("id").asLong();
        long hueco = enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId":%d,"codigo":"PLU%d","nombre":"Hueco","tipoUbicacion":"GENERAL","permitePicking":true}"""
                .formatted(otra, producto), 201).path("id").asLong();
        enviar(post("/api/v1/recepciones").header("Idempotency-Key", java.util.UUID.randomUUID().toString()), """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL","lineas":[{"productoId":%d,"unidadId":%d,"ubicacionId":%d,
                "cantidad":5,"precioUnitario":2.00,"numeroLote":"%s","fechaVencimiento":"%s"}]}"""
                .formatted(otra, producto, unidadId, hueco, lote, hoy().plusDays(90)), 201);
        long contenedor = primera.path("contenedorId").asLong();
        reservar(contenedor, 3);

        JsonNode respuesta = porLote(producto);
        assertEquals(2, respuesta.at("/lotes/totalElementos").asInt(), respuesta.toString());
        JsonNode fila = porLote(producto, "bodegaId", Long.toString(bodegaId)).at("/lotes/contenido/0");
        assertDecimal(10, fila.path("saldo"));
        assertDecimal(3, fila.path("reservado"));
        assertDecimal(7, fila.path("disponible"));
        assertEquals(2, fila.path("contenedores").asInt());
        assertDecimal(15, respuesta.at("/totales/0/saldo"));
        assertEquals("Segunda", porLote(producto, "bodegaId", Long.toString(otra))
                .at("/lotes/contenido/0/bodegaNombre").asText());

        long loteId = fila.path("loteId").asLong();
        assertEquals(2, porLote(producto, "loteId", Long.toString(loteId)).at("/lotes/totalElementos").asInt());
        JsonNode contenedores = enviar(get("/api/v1/lotes/{id}/contenedores", loteId), null, 200);
        assertEquals(3, contenedores.path("totalElementos").asInt());
        JsonNode enBodega = enviar(get("/api/v1/lotes/{id}/contenedores", loteId)
                .param("bodegaId", Long.toString(otra)), null, 200);
        assertEquals(1, enBodega.path("totalElementos").asInt());
        assertEquals("BODEGA", enBodega.at("/contenido/0/ruta/0/tipo").asText());
        assertEquals("UBICACION", enBodega.at("/contenido/0/ruta/1/tipo").asText());
        assertEquals("Hueco", enBodega.at("/contenido/0/ruta/1/nombre").asText());
        assertTrue(!enBodega.at("/contenido/0/codigoBarras").asText().isBlank());
        assertEquals(1, enviar(get("/api/v1/lotes/{id}/contenedores", loteId).param("tamanio", "1")
                .param("pagina", "2"), null, 200).path("contenido").size());
    }

    @Test
    void losAgotadosSoloSalenSiSePiden() throws Exception {
        long producto = siguienteProducto();
        long contenedor = recepcionarLote(producto, ubicacionId, 4, "A" + producto, null)
                .path("contenedorId").asLong();
        long orden = enviar(post("/api/v1/picking").header("Idempotency-Key", java.util.UUID.randomUUID().toString()), """
                {"bodegaId":%d,"tipoPicking":"GENERAL","lineas":[{"productoId":%d,"unidadId":%d,
                "cantidadSolicitada":4,"contenedorId":%d}]}""".formatted(bodegaId, producto, unidadId, contenedor), 201)
                .path("id").asLong();
        enviar(patch("/api/v1/picking/{id}/ejecutar", orden), null, 200);
        assertEquals(0, jdbc.queryForObject("SELECT SUM(cantidad) FROM inv_operaciones WHERE contenedor_id = ?",
                java.math.BigDecimal.class, contenedor).signum(), "el picking debe agotar el contenedor");

        JsonNode sin = porLote(producto);
        assertEquals(0, sin.at("/lotes/totalElementos").asInt(), sin.toString());
        assertEquals(0, sin.path("totales").size());
        JsonNode con = porLote(producto, "incluirAgotados", "true");
        assertEquals(1, con.at("/lotes/totalElementos").asInt());
        assertDecimal(0, con.at("/lotes/contenido/0/saldo"));
        assertEquals(0, con.at("/lotes/contenido/0/contenedores").asInt());
        long loteId = con.at("/lotes/contenido/0/loteId").asLong();
        assertEquals(0, enviar(get("/api/v1/lotes/{id}/contenedores", loteId), null, 200)
                .path("totalElementos").asInt());
        assertEquals(1, enviar(get("/api/v1/lotes/{id}/contenedores", loteId).param("incluirAgotados", "true"),
                null, 200).path("totalElementos").asInt());
    }

    @Test
    void otraEmpresaNoVeNada() throws Exception {
        long producto = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 2, "X" + producto, null);
        long loteId = porLote(producto).at("/lotes/contenido/0/loteId").asLong();
        Empresa otra = empresaRepository.findAll().stream().filter(e -> "EB-PL-OTRA".equals(e.getCodigo())).findFirst()
                .orElseGet(() -> empresaRepository.save(Empresa.builder().codigo("EB-PL-OTRA").nombre("Otra").build()));
        autenticarEmpresa(otra.getId());
        try {
            assertEquals(0, porLote(producto, "incluirAgotados", "true").at("/lotes/totalElementos").asInt());
            assertEquals(0, porLote(producto, "loteId", Long.toString(loteId)).at("/totales").size());
            mockMvc.perform(get("/api/v1/lotes/{id}/contenedores", loteId).header("Authorization", AUTORIZACION))
                    .andExpect(status().isNotFound());
        } finally {
            autenticarAdministrador(empresaId);
        }
    }
}
