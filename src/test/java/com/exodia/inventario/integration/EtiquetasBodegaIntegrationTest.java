package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class EtiquetasBodegaIntegrationTest extends AlmacenIntegrationBase {

    @BeforeEach
    void preparar() {
        prepararEscenario("ETB");
    }

    private String barras(long id) throws Exception {
        return datos(consultar("/api/v1/ubicaciones/{id}", id)).path("codigoBarras").asText();
    }

    private long conEtiqueta() throws Exception {
        return ubicacion("\"codigoBarras\":\"" + codigo("BC") + "\"");
    }

    private void leer(String codigo, int esperado) throws Exception {
        consultar("/api/v1/lecturas?codigo={c}", codigo).andExpect(status().is(esperado));
    }

    @Test
    void laEtiquetaReemplazadaRespondeQueLoFueYNoSeReutiliza() throws Exception {
        long id = conEtiqueta();
        String viejo = barras(id);
        String clave = codigo("K");
        String cuerpo = "{\"motivo\":\"DANADA\"}";

        JsonNode primero = datos(pedir(post("/api/v1/etiquetas/ubicaciones/{id}/reemplazar", id)
                .header("Idempotency-Key", clave), cuerpo).andExpect(status().isCreated()));
        JsonNode repetido = datos(pedir(post("/api/v1/etiquetas/ubicaciones/{id}/reemplazar", id)
                .header("Idempotency-Key", clave), cuerpo).andExpect(status().isCreated()));

        String nuevo = primero.path("codigoNuevo").asText();
        assertEquals(viejo + "-R2", nuevo);
        assertEquals(nuevo, repetido.path("codigoNuevo").asText());
        assertEquals(nuevo, barras(id));
        consultar("/api/v1/lecturas?codigo={c}", viejo).andExpect(status().isGone())
                .andExpect(jsonPath("$.codigoError").value("INV-041"))
                .andExpect(jsonPath("$.codigoNuevo").value(nuevo));
        leer(nuevo, 200);

        enviar("/api/v1/ubicaciones", "{\"bodegaId\":%d,\"codigo\":\"%s\",\"nombre\":\"x\",\"codigoBarras\":\"%s\"}"
                .formatted(bodegaId, codigo("U"), viejo)).andExpect(status().isConflict());
        enviar("/api/v1/etiquetas/ubicaciones/{id}/reemplazar",
                "{\"motivo\":\"PERDIDA\",\"codigoNuevo\":\"%s\"}".formatted(viejo), id)
                .andExpect(status().isConflict());
        assertEquals(1, datos(consultar("/api/v1/etiquetas/ubicaciones/{id}/historial", id)).size());

        Empresa otra = empresaRepository.save(Empresa.builder().codigo(codigo("ET")).nombre("Otra").build());
        autenticarEmpresa(otra.getId());
        enviar("/api/v1/etiquetas/ubicaciones/{id}/reemplazar", cuerpo, id).andExpect(status().isNotFound());
        leer(viejo, 404);
        autenticarEmpresa(empresaId);
    }

    @Test
    void cambiarElCodigoAManoTambienDejaHistorial() throws Exception {
        long id = conEtiqueta();
        String viejo = barras(id);
        parchar("/api/v1/ubicaciones/{id}", "{\"codigoBarras\":\"%s\"}".formatted(codigo("BC")), id)
                .andExpect(status().isOk());

        leer(viejo, 410);
    }

    @Test
    void todaLaBodegaIncluyeLasUbicacionesSinNodo() throws Exception {
        long id = conEtiqueta();
        ubicacion("\"zona\":\"3\",\"crearNodos\":true");

        JsonNode resumen = datos(consultar("/api/v1/etiquetas/bodegas/{b}/todas", bodegaId).andExpect(status().isOk()));
        assertTrue(resumen.path("nodos").asInt() >= 1);
        var zpl = consultar("/api/v1/etiquetas/bodegas/{b}/todas/zpl", bodegaId).andExpect(status().isOk())
                .andReturn().getResponse();
        assertTrue(zpl.getHeader("Content-Disposition").contains("bodega-" + bodegaId));
        assertEquals(resumen.path("total").asInt(), zpl.getContentAsString().split("\\^XA", -1).length - 1);
        assertTrue(zpl.getContentAsString().contains(barras(id)));
        consultar("/api/v1/etiquetas/bodegas/{b}/todas/zpl", Long.MAX_VALUE).andExpect(status().isNotFound());
    }
}
