package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class ConfiguracionAlmacenIntegrationTest extends AlmacenIntegrationBase {

    @BeforeEach
    void preparar() {
        prepararEscenario("CFA");
    }

    private long version() throws Exception {
        return datos(consultar("/api/v1/config-almacen")).path("version").asLong();
    }

    private void cambiarTipo(String categoria, String codigo, String campos) throws Exception {
        reemplazar("/api/v1/config-almacen", "{\"version\":%d,\"tipos\":[{\"categoria\":\"%s\",\"codigo\":\"%s\",%s}]}"
                .formatted(version(), categoria, codigo, campos)).andExpect(status().isOk());
    }

    private static JsonNode tipo(JsonNode lista, String codigo) {
        for (JsonNode tipo : lista) {
            if (tipo.path("codigo").asText().equals(codigo)) return tipo;
        }
        throw new AssertionError(codigo);
    }

    @Test
    void sinConfiguracionRigenLosValoresDelSistema() throws Exception {
        Empresa nueva = empresaRepository.save(Empresa.builder().codigo(codigo("EB")).nombre("Nueva").build());
        autenticarEmpresa(nueva.getId());

        JsonNode config = datos(consultar("/api/v1/config-almacen").andExpect(status().isOk()));
        assertEquals(0, config.path("version").asLong());
        assertEquals("DESEMPATE", config.path("prioridadZona").asText());
        assertEquals(9, config.path("tiposZona").size());
        assertEquals(false, tipo(config.path("tiposZona"), "CUARENTENA").path("despacha").asBoolean());
        assertEquals(true, tipo(config.path("tiposUbicacion"), "PRODUCCION").path("retirado").asBoolean());
        assertEquals(false, tipo(config.path("tiposUbicacion"), "STANDBY").path("desactivable").asBoolean());
    }

    @Test
    void elNombrePropioYLaVersionSeGuardan() throws Exception {
        long anterior = version();
        cambiarTipo("ZONA", "RECIBO", "\"nombre\":\"Andén\"");

        JsonNode config = datos(consultar("/api/v1/config-almacen"));
        assertEquals("Andén", tipo(config.path("tiposZona"), "RECIBO").path("nombre").asText());
        assertEquals("Recibo", tipo(config.path("tiposZona"), "RECIBO").path("nombreSistema").asText());
        reemplazar("/api/v1/config-almacen", "{\"version\":%d,\"mermaExigeApartar\":false}".formatted(anterior))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigoError").value("INV-008"));
    }

    @Test
    void unTipoDesactivadoNoAdmiteAltasPeroLoExistenteSigue() throws Exception {
        long existente = zona("BULK");
        cambiarTipo("ZONA", "BULK", "\"activo\":false");

        enviar("/api/v1/ubicaciones", "{\"bodegaId\":%d,\"codigo\":\"%s\",\"nombre\":\"x\",\"tipoZona\":\"BULK\"}"
                .formatted(bodegaId, codigo("U")))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigoError").value("INV-043"));
        parchar("/api/v1/ubicaciones/{id}", "{\"nombre\":\"Renombrada\",\"tipoZona\":\"BULK\"}", existente)
                .andExpect(status().isOk());
        cambiarTipo("ZONA", "BULK", "\"activo\":true");
    }

    @Test
    void loQueElSistemaNecesitaNoSeDesactivaYSeDiceElMotivo() throws Exception {
        reemplazar("/api/v1/config-almacen",
                "{\"version\":%d,\"tipos\":[{\"categoria\":\"UBICACION\",\"codigo\":\"STANDBY\",\"activo\":false}]}"
                        .formatted(version()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigoError").value("INV-042"))
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("standby")));
        enviar("/api/v1/ubicaciones",
                "{\"bodegaId\":%d,\"codigo\":\"%s\",\"nombre\":\"x\",\"tipoUbicacion\":\"PRODUCCION\"}"
                        .formatted(bodegaId, codigo("U")))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigoError").value("INV-043"));
    }

    @Test
    void lasUbicacionesPorDefectoSeEligenSolasYSeValidan() throws Exception {
        String ruta = "/api/v1/config-almacen/bodegas/{id}/ubicaciones-defecto";
        long recibo = zona("RECIBO");
        long otroRecibo = zona("RECIBO");
        zona("MERMA");

        JsonNode defectos = datos(consultar(ruta, bodegaId).andExpect(status().isOk()));
        assertEquals("AUTOMATICA", defectos.at("/merma/origen").asText());

        reemplazar(ruta, "{\"version\":%d,\"recibo\":%d}".formatted(defectos.path("version").asLong(), otroRecibo),
                bodegaId).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.recibo.efectivaId").value(otroRecibo))
                .andExpect(jsonPath("$.datos.recibo.origen").value("CONFIGURADA"));
        long version = datos(consultar(ruta, bodegaId)).path("version").asLong();
        reemplazar(ruta, "{\"version\":%d,\"merma\":%d}".formatted(version, recibo), bodegaId)
                .andExpect(status().isBadRequest());

        Empresa otra = empresaRepository.save(Empresa.builder().codigo(codigo("EB")).nombre("Otra").build());
        autenticarEmpresa(otra.getId());
        consultar(ruta, bodegaId).andExpect(status().isNotFound());
        autenticarEmpresa(empresaId);
    }
}
