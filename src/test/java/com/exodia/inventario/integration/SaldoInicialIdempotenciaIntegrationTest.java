package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class SaldoInicialIdempotenciaIntegrationTest extends EscenarioBodegaIntegrationTest {

    @BeforeEach
    void setUp() {
        prepararEscenario("SI");
    }

    @Test
    void saldoInicialSinReferenciaCreaStockYElKardexLoDistingue() throws Exception {
        JsonNode recepcion = recepcionar("SALDO_INICIAL", 700, 40);
        assertEquals("SALDO_INICIAL", recepcion.path("tipoRecepcion").asText());
        long contenedorId = recepcion.at("/lineas/0/contenedorId").asLong();

        mockMvc.perform(get("/api/v1/inventario/stock/contenedor/{id}", contenedorId)
                        .header("Authorization", AUTORIZACION))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos").value(40));

        String kardex = mockMvc.perform(get("/api/v1/inventario/kardex")
                        .header("Authorization", AUTORIZACION).param("productoId", "700")
                        .param("bodegaId", bodegaId.toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        boolean distinguido = false;
        for (JsonNode op : json.readTree(kardex).at("/datos/contenido")) {
            distinguido |= "SALDO_INICIAL".equals(op.path("tipoOperacionCodigo").asText());
        }
        assertTrue(distinguido, "el kardex debe mostrar la operacion SALDO_INICIAL");
    }

    @Test
    void recepcionManualSigueSiendoRecepcionEnElKardex() throws Exception {
        recepcionar("MANUAL", 701, 5);
        String kardex = mockMvc.perform(get("/api/v1/inventario/kardex")
                        .header("Authorization", AUTORIZACION).param("productoId", "701")
                        .param("bodegaId", bodegaId.toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("RECEPCION", json.readTree(kardex).at("/datos/contenido/0/tipoOperacionCodigo").asText());
    }

    @Test
    void conteoConLaMismaClaveDevuelveElMismoResultadoYOtroCuerpoEsConflicto() throws Exception {
        String clave = "cnt-" + java.util.UUID.randomUUID();
        String cuerpo = "{\"bodegaId\":%d,\"comentarios\":\"Ciclico\"}".formatted(bodegaId);
        String primero = crear("/api/v1/conteos", clave, cuerpo, 201);
        assertEquals(primero, crear("/api/v1/conteos", clave, cuerpo, 201));
        crear("/api/v1/conteos", clave, cuerpo.replace("Ciclico", "Otro"), 409);
        crear("/api/v1/conteos", "clave invalida!", cuerpo, 400);
        String sinClave = crear("/api/v1/conteos", null, cuerpo, 201);
        assertTrue(!sinClave.equals(primero));
    }

    @Test
    void ajusteConLaMismaClaveSeAplicaUnaSolaVez() throws Exception {
        JsonNode recepcion = recepcionar("MANUAL", 702, 50);
        long contenedorId = recepcion.at("/lineas/0/contenedorId").asLong();
        String clave = "aju-" + java.util.UUID.randomUUID();
        String cuerpo = """
                {"bodegaId":%d,"tipoAjusteCodigo":"CANTIDAD","motivo":"Merma","lineas":[
                {"contenedorId":%d,"cantidadNueva":30}]}
                """.formatted(bodegaId, contenedorId);
        String primero = crear("/api/v1/ajustes", clave, cuerpo, 201);
        assertEquals(primero, crear("/api/v1/ajustes", clave, cuerpo, 201));
        mockMvc.perform(get("/api/v1/inventario/stock/contenedor/{id}", contenedorId)
                        .header("Authorization", AUTORIZACION))
                .andExpect(jsonPath("$.datos").value(30));
        crear("/api/v1/ajustes", clave, cuerpo.replace("\"cantidadNueva\":30", "\"cantidadNueva\":20"), 409);
    }

    @Test
    void transferenciaConLaMismaClaveCreaUnaSolaTransferencia() throws Exception {
        recepcionar("MANUAL", 703, 60);
        var destino = bodegaRepository.save(com.exodia.inventario.domain.modelo.catalogo.Bodega.builder()
                .empresa(empresaRepository.findById(empresaId).orElseThrow())
                .codigo("B-SI-D" + System.nanoTime() % 100000).nombre("Destino").build());
        String clave = "trf-" + java.util.UUID.randomUUID();
        String cuerpo = """
                {"bodegaOrigenId":%d,"bodegaDestinoId":%d,"tipoTransferencia":"POR_PRODUCTO","lineas":[
                {"productoId":703,"unidadId":%d,"cantidadSolicitada":10}]}
                """.formatted(bodegaId, destino.getId(), unidadId);
        String primero = crear("/api/v1/transferencias", clave, cuerpo, 201);
        assertEquals(primero, crear("/api/v1/transferencias", clave, cuerpo, 201));
        crear("/api/v1/transferencias", clave, cuerpo.replace(":10}", ":11}"), 409);
    }

    private String crear(String ruta, String clave, String cuerpo, int estado) throws Exception {
        var peticion = post(ruta).header("Authorization", AUTORIZACION)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        if (clave != null) peticion.header("Idempotency-Key", clave);
        var resultado = mockMvc.perform(peticion).andExpect(status().is(estado)).andReturn();
        if (estado != 201) return "";
        JsonNode datos = json.readTree(resultado.getResponse().getContentAsString()).path("datos");
        return datos.path("id").asText() + "|" + datos.path("creadoEn").asText();
    }
}
