package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

abstract class EscenarioLotesIntegrationTest extends EscenarioBodegaIntegrationTest {

    private static final AtomicLong PRODUCTOS = new AtomicLong(20_000);
    private static final AtomicLong VENTAS = new AtomicLong(500_000);

    protected long siguienteProducto() {
        return PRODUCTOS.incrementAndGet();
    }

    protected long siguienteVenta() {
        return VENTAS.incrementAndGet();
    }

    protected JsonNode enviar(MockHttpServletRequestBuilder peticion, String cuerpo, int esperado) throws Exception {
        peticion.header("Authorization", AUTORIZACION);
        if (cuerpo != null) peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        var respuesta = mockMvc.perform(peticion).andReturn().getResponse();
        assertEquals(esperado, respuesta.getStatus(), respuesta.getContentAsString());
        return json.readTree(respuesta.getContentAsString()).path("datos");
    }

    protected JsonNode cuerpoDe(MockHttpServletRequestBuilder peticion, String cuerpo, int esperado) throws Exception {
        peticion.header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        var respuesta = mockMvc.perform(peticion).andReturn().getResponse();
        assertEquals(esperado, respuesta.getStatus(), respuesta.getContentAsString());
        return json.readTree(respuesta.getContentAsString());
    }

    protected JsonNode recepcionarLote(long producto, long ubicacion, int cantidad, String lote, LocalDate vence)
            throws Exception {
        String cuerpo = """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL","lineas":[{"productoId":%d,"unidadId":%d,"ubicacionId":%d,
                "cantidad":%d,"precioUnitario":2.00%s%s}]}""".formatted(bodegaId, producto, unidadId, ubicacion, cantidad,
                lote == null ? "" : ",\"numeroLote\":\"" + lote + "\"",
                vence == null ? "" : ",\"fechaVencimiento\":\"" + vence + "\"");
        return enviar(post("/api/v1/recepciones").header("Idempotency-Key", java.util.UUID.randomUUID().toString()),
                cuerpo, 201).at("/lineas/0");
    }

    protected JsonNode consultar(String parametro, String valor) throws Exception {
        return enviar(get("/api/v1/existencias/alcance").param(parametro, valor), null, 200);
    }

    protected JsonNode consultar(String parametro, String tipo, long id) throws Exception {
        return enviar(get("/api/v1/existencias/alcance").param(parametro, tipo).param("id", Long.toString(id)),
                null, 200);
    }

    protected static void assertDecimal(int esperado, JsonNode valor) {
        assertEquals(0, new BigDecimal(valor.asText()).compareTo(BigDecimal.valueOf(esperado)), valor.toString());
    }
}
