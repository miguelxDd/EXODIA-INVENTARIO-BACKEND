package com.exodia.inventario.integration;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

abstract class AlmacenIntegrationBase extends EscenarioBodegaIntegrationTest {

    protected ResultActions pedir(MockHttpServletRequestBuilder peticion, String cuerpo) throws Exception {
        peticion.header("Authorization", AUTORIZACION);
        if (cuerpo != null) {
            peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        }
        return mockMvc.perform(peticion);
    }

    protected ResultActions consultar(String ruta, Object... variables) throws Exception {
        return pedir(get(ruta, variables), null);
    }

    protected ResultActions enviar(String ruta, String cuerpo, Object... variables) throws Exception {
        return pedir(post(ruta, variables).header("Idempotency-Key", UUID.randomUUID().toString()), cuerpo);
    }

    protected ResultActions parchar(String ruta, String cuerpo, Object... variables) throws Exception {
        return pedir(patch(ruta, variables), cuerpo);
    }

    protected ResultActions reemplazar(String ruta, String cuerpo, Object... variables) throws Exception {
        return pedir(put(ruta, variables), cuerpo);
    }

    protected JsonNode datos(ResultActions resultado) throws Exception {
        return json.readTree(resultado.andReturn().getResponse().getContentAsString()).path("datos");
    }

    protected static String codigo(String prefijo) {
        return prefijo + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    /** Ubicación nueva de la bodega del escenario; extra son campos JSON adicionales, sin llaves. */
    protected long ubicacion(String extra) throws Exception {
        String codigo = codigo("U");
        String cuerpo = "{\"bodegaId\":%d,\"codigo\":\"%s\",\"nombre\":\"%s\"%s}"
                .formatted(bodegaId, codigo, codigo, extra.isEmpty() ? "" : "," + extra);
        return datos(enviar("/api/v1/ubicaciones", cuerpo).andExpect(status().isCreated())).path("id").asLong();
    }

    protected long zona(String zona) throws Exception {
        return ubicacion("\"tipoZona\":\"" + zona + "\"");
    }

    protected ResultActions recibirEn(long ubicacion, long producto, int cantidad, String extraLinea,
                                      String comentarios) throws Exception {
        String cuerpo = """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL"%s,"lineas":[{"productoId":%d,"unidadId":%d,"cantidad":%d,
                "precioUnitario":3.00%s%s}]}
                """.formatted(bodegaId, comentarios == null ? "" : ",\"comentarios\":\"" + comentarios + "\"",
                producto, unidadId, cantidad, ubicacion == 0 ? "" : ",\"ubicacionId\":" + ubicacion, extraLinea);
        return enviar("/api/v1/recepciones", cuerpo);
    }

    protected long contenedorEn(long ubicacion, long producto, int cantidad) throws Exception {
        return datos(recibirEn(ubicacion, producto, cantidad, "", "Ingreso de prueba").andExpect(status().isCreated()))
                .at("/lineas/0/contenedorId").asLong();
    }
}
