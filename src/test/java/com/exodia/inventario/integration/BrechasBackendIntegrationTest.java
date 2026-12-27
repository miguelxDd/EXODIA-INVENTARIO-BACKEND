package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class BrechasBackendIntegrationTest extends AlmacenIntegrationBase {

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
}
