package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class UbicacionesSinSorpresasIntegrationTest extends AlmacenIntegrationBase {

    @BeforeEach
    void preparar() {
        prepararEscenario("USS");
    }

    private String conRuta(String codigo, String pasillo, boolean crear) {
        return """
                {"bodegaId":%d,"codigo":"%s","nombre":"x","zona":"77","pasillo":"%s"%s}
                """.formatted(bodegaId, codigo, pasillo, crear ? ",\"crearNodos\":true" : "");
    }

    @Test
    void laRutaEnTextoNoCreaNodosSinPedirlo() throws Exception {
        String pasillo = String.valueOf((int) (Math.random() * 8000) + 100);
        enviar("/api/v1/ubicaciones", conRuta(codigo("U"), pasillo, false))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigoError").value("INV-040"))
                .andExpect(jsonPath("$.nodosFaltantes[-1:].tipo").value("PASILLO"));
        JsonNode previa = datos(enviar("/api/v1/ubicaciones/vista-previa", conRuta(codigo("U"), pasillo, false))
                .andExpect(status().isOk()));
        assertTrue(previa.path("nodosACrear").size() >= 1);

        enviar("/api/v1/ubicaciones", conRuta(codigo("U"), pasillo, true)).andExpect(status().isCreated());
        enviar("/api/v1/ubicaciones", conRuta(codigo("U"), pasillo, false)).andExpect(status().isCreated());
    }

    @Test
    void elPatchVaciaLoQueSeLePide() throws Exception {
        long id = datos(enviar("/api/v1/ubicaciones", conRuta(codigo("U"), "5", true))
                .andExpect(status().isCreated())).path("id").asLong();
        parchar("/api/v1/ubicaciones/{id}", "{\"ambiente\":\"SECO\",\"posicion\":\"01\",\"maximoContenedores\":3}", id)
                .andExpect(status().isOk());

        JsonNode vaciada = datos(parchar("/api/v1/ubicaciones/{id}",
                "{\"limpiar\":[\"ambiente\",\"maximoContenedores\",\"pasillo\"]}", id).andExpect(status().isOk()));
        assertTrue(!vaciada.hasNonNull("ambiente"));
        assertTrue(!vaciada.hasNonNull("maximoContenedores"));
        assertTrue(!vaciada.hasNonNull("pasillo"));
        assertEquals("01", vaciada.path("posicion").asText());
        assertTrue(vaciada.path("ruta").asText().contains("Zona"));
        assertTrue(!vaciada.path("ruta").asText().contains("Pasillo"));

        vaciada = datos(parchar("/api/v1/ubicaciones/{id}", "{\"limpiar\":[\"nodoId\"]}", id).andExpect(status().isOk()));
        assertTrue(!vaciada.hasNonNull("nodoId"));
        assertTrue(!vaciada.hasNonNull("zona"));

        parchar("/api/v1/ubicaciones/{id}", "{\"posicion\":\"2\",\"limpiar\":[\"posicion\"]}", id)
                .andExpect(status().isBadRequest());
        parchar("/api/v1/ubicaciones/{id}", "{\"limpiar\":[\"codigo\"]}", id).andExpect(status().isBadRequest());
    }

    @Test
    void elCodigoSeSugiereDelNodoYLaPosicion() throws Exception {
        long existente = datos(enviar("/api/v1/ubicaciones", conRuta(codigo("U"), "6", true))
                .andExpect(status().isCreated())).path("nodoId").asLong();
        String posicion = codigo("P");
        String cuerpo = "{\"bodegaId\":%d,\"nodoId\":%d,\"posicion\":\"%s\"}".formatted(bodegaId, existente, posicion);

        JsonNode previa = datos(enviar("/api/v1/ubicaciones/vista-previa", cuerpo).andExpect(status().isOk()));
        assertTrue(previa.path("codigo").asText().endsWith("-" + posicion));
        JsonNode creada = datos(enviar("/api/v1/ubicaciones", cuerpo).andExpect(status().isCreated()));
        assertEquals(previa.path("codigo").asText(), creada.path("codigo").asText());
        assertEquals(previa.path("codigoBarras").asText(), creada.path("codigoBarras").asText());
        assertTrue(datos(enviar("/api/v1/ubicaciones/vista-previa", cuerpo)).path("codigoOcupado").asBoolean());

        JsonNode pagina = datos(consultar("/api/v1/ubicaciones/buscar?texto={t}&bodegaId={b}", posicion.toLowerCase(),
                bodegaId).andExpect(status().isOk()));
        assertEquals(1, pagina.path("totalElementos").asInt());

        Empresa otra = empresaRepository.save(Empresa.builder().codigo(codigo("EU")).nombre("Otra").build());
        autenticarEmpresa(otra.getId());
        assertEquals(0, datos(consultar("/api/v1/ubicaciones/buscar?texto={t}", posicion)).path("totalElementos").asInt());
        autenticarEmpresa(empresaId);
    }
}
