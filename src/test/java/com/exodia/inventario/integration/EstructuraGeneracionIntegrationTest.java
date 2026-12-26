package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class EstructuraGeneracionIntegrationTest extends EscenarioBodegaIntegrationTest {

    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        prepararEscenario("GN");
    }

    private static final String PLAN = """
            {"simular":%s,"niveles":[
              {"tipo":"ZONA","cantidad":2,"prefijo":"%s","digitos":2},
              {"tipo":"PASILLO","cantidad":10,"digitos":2},
              {"tipo":"ESTANTE","cantidad":4,"digitos":2},
              {"tipo":"NIVEL","cantidad":5,"digitos":1}],
             "ubicaciones":{"cantidad":3,"digitos":2}}""";

    private ResultActions generar(String clave, String cuerpo) throws Exception {
        var peticion = post("/api/v1/estructura/bodegas/{id}/generaciones", bodegaId)
                .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        if (clave != null) peticion.header("Idempotency-Key", clave);
        return mockMvc.perform(peticion);
    }

    private long contar(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    @Test
    void simulaYGeneraUnaBodegaCompletaDeUnaVez() throws Exception {
        String prefijo = "SA";
        JsonNode simulacion = json.readTree(generar(null, PLAN.formatted("true", prefijo))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("datos");
        assertTrue(simulacion.path("simulada").asBoolean());
        assertEquals(502 + 1200, simulacion.path("total").asInt());
        assertEquals(502 + 1200, simulacion.path("creados").asInt());
        assertEquals(0, simulacion.path("existentes").asInt());
        assertEquals("SA01", simulacion.at("/muestra/0").asText());
        assertEquals("SA02", simulacion.at("/muestra/1").asText());
        assertEquals("SA01-P01", simulacion.at("/muestra/2").asText());
        assertEquals(0, contar("SELECT count(*) FROM inv_nodos_estructura WHERE bodega_id = ? AND codigo LIKE 'SA%'", bodegaId));

        String clave = UUID.randomUUID().toString();
        JsonNode real = json.readTree(generar(clave, PLAN.formatted("false", prefijo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("datos");
        assertEquals(502 + 1200, real.path("creados").asInt());
        assertEquals(2, real.at("/detalle/0/creados").asInt());
        assertEquals("NIVEL", real.at("/detalle/3/tipo").asText());
        assertEquals(400, real.at("/detalle/3/creados").asInt());
        assertEquals("UBICACION", real.at("/detalle/4/tipo").asText());
        assertEquals(1200, real.at("/detalle/4/creados").asInt());
        assertEquals(502, contar("SELECT count(*) FROM inv_nodos_estructura WHERE bodega_id = ? AND codigo LIKE 'SA%'", bodegaId));
        assertEquals(1200, contar("SELECT count(*) FROM inv_ubicaciones WHERE bodega_id = ? AND nodo_id IS NOT NULL AND codigo LIKE 'SA%'", bodegaId));
        assertEquals(1, contar("SELECT count(*) FROM inv_nodos_estructura WHERE bodega_id = ? AND codigo = 'SA02-P10-E04-N5'", bodegaId));
        assertEquals("B-GN-SA02-P10-E04-N5-03", jdbc.queryForObject(
                "SELECT codigo_barras FROM inv_ubicaciones WHERE bodega_id = ? AND codigo = 'SA02-P10-E04-N5-03'", String.class, bodegaId));
        assertEquals("SA02", jdbc.queryForObject(
                "SELECT zona FROM inv_ubicaciones WHERE bodega_id = ? AND codigo = 'SA02-P10-E04-N5-03'", String.class, bodegaId));

        JsonNode repetida = json.readTree(generar(clave, PLAN.formatted("false", prefijo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("datos");
        assertEquals(real, repetida);
        assertEquals(502, contar("SELECT count(*) FROM inv_nodos_estructura WHERE bodega_id = ? AND codigo LIKE 'SA%'", bodegaId));

        JsonNode otraClave = json.readTree(generar(UUID.randomUUID().toString(), PLAN.formatted("false", prefijo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("datos");
        assertEquals(0, otraClave.path("creados").asInt());
        assertEquals(1702, otraClave.path("existentes").asInt());
        assertEquals(502, contar("SELECT count(*) FROM inv_nodos_estructura WHERE bodega_id = ? AND codigo LIKE 'SA%'", bodegaId));

        generar(clave, PLAN.formatted("false", "SB")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigoError").value("INV-409"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/lecturas").param("codigo", "B-GN-SA02-P10-E04-N5").header("Authorization", AUTORIZACION))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.tipo").value("NIVEL"));
    }

    @Test
    void sinClaveOClaveInvalidaEsBadRequestPeroLaSimulacionNoLaNecesita() throws Exception {
        String plan = """
                {"niveles":[{"tipo":"ZONA","cantidad":1,"prefijo":"SC"}]}""";
        generar(null, plan).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigoError").value("INV-400"));
        generar("clave con espacios", plan).andExpect(status().isBadRequest());
        generar(null, plan.replace("{", "{\"simular\":true,")).andExpect(status().isOk());
        assertEquals(0, contar("SELECT count(*) FROM inv_nodos_estructura WHERE bodega_id = ? AND codigo LIKE 'SC%'", bodegaId));
    }

    @Test
    void rechazaPlanesQueSuperanElTopeOViolanLaJerarquia() throws Exception {
        generar(UUID.randomUUID().toString(), """
                {"niveles":[{"tipo":"ZONA","cantidad":100,"prefijo":"TP"},{"tipo":"PASILLO","cantidad":100},
                 {"tipo":"ESTANTE","cantidad":10}]}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("5000")));
        generar(null, """
                {"simular":true,"niveles":[{"tipo":"ZONA","cantidad":1},{"tipo":"NIVEL","cantidad":1}]}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigoError").value("INV-004"));
        generar(null, """
                {"simular":true,"niveles":[{"tipo":"ZONA","cantidad":1}],"ubicaciones":{"cantidad":2000}}""")
                .andExpect(status().isBadRequest());
        generar(null, """
                {"simular":true,"niveles":[]}""").andExpect(status().isBadRequest());
        generar(null, """
                {"simular":true,"padreId":99999999,"niveles":[{"tipo":"PASILLO","cantidad":1}]}""").andExpect(status().isNotFound());
    }

    @Test
    void generaBajoUnNodoExistenteYRespetaLoYaCreado() throws Exception {
        generar(UUID.randomUUID().toString(), """
                {"niveles":[{"tipo":"ZONA","cantidad":1,"prefijo":"GB"}]}""").andExpect(status().isCreated());
        long zonaId = contar("SELECT id FROM inv_nodos_estructura WHERE bodega_id = ? AND codigo = 'GB01'", bodegaId);
        String plan = """
                {"padreId":%d,"niveles":[{"tipo":"PASILLO","cantidad":2},{"tipo":"ESTANTE","cantidad":2}],
                 "ubicaciones":{"cantidad":2,"prefijo":"A","digitos":1,"tipoUbicacion":"GENERAL"}}""".formatted(zonaId);
        JsonNode primera = json.readTree(generar(UUID.randomUUID().toString(), plan).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).path("datos");
        assertEquals(2 + 4 + 8, primera.path("creados").asInt());
        assertEquals("GB01-P02-E02-A2", jdbc.queryForObject(
                "SELECT codigo FROM inv_ubicaciones WHERE bodega_id = ? AND codigo = 'GB01-P02-E02-A2'", String.class, bodegaId));

        String ampliado = plan.replace("\"cantidad\":2},{\"tipo\":\"ESTANTE\"", "\"cantidad\":3},{\"tipo\":\"ESTANTE\"");
        JsonNode segunda = json.readTree(generar(UUID.randomUUID().toString(), ampliado).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).path("datos");
        assertEquals(1 + 2 + 4, segunda.path("creados").asInt());
        assertEquals(14, segunda.path("existentes").asInt());
    }

    @Test
    void dosGeneracionesConcurrentesNoDuplicanNiFallan() throws Exception {
        String plan = """
                {"niveles":[{"tipo":"ZONA","cantidad":1,"prefijo":"CC"},{"tipo":"PASILLO","cantidad":5},
                 {"tipo":"ESTANTE","cantidad":3}]}""";
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> tarea = () -> generar(UUID.randomUUID().toString(), plan).andReturn().getResponse().getStatus();
            Future<Integer> a = pool.submit(tarea);
            Future<Integer> b = pool.submit(tarea);
            assertEquals(201, a.get());
            assertEquals(201, b.get());
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1 + 5 + 15, contar("SELECT count(*) FROM inv_nodos_estructura WHERE bodega_id = ? AND codigo LIKE 'CC%'", bodegaId));
    }

    @Test
    void otraEmpresaNoGeneraEnLaBodegaAjena() throws Exception {
        Empresa otra = empresaRepository.findAll().stream().filter(e -> "EB-GN-OTRA".equals(e.getCodigo())).findFirst()
                .orElseGet(() -> empresaRepository.save(Empresa.builder().codigo("EB-GN-OTRA").nombre("Otra").build()));
        autenticarEmpresa(otra.getId());
        try {
            generar(UUID.randomUUID().toString(), """
                    {"niveles":[{"tipo":"ZONA","cantidad":1,"prefijo":"AJ"}]}""").andExpect(status().isNotFound());
        } finally {
            autenticarEmpresa(empresaId);
        }
        assertEquals(0, contar("SELECT count(*) FROM inv_nodos_estructura WHERE codigo LIKE 'AJ%'"));
    }
}
