package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class AlcanceExistenciasIntegrationTest extends EscenarioLotesIntegrationTest {

    @BeforeEach
    void setUp() {
        prepararEscenario("AL");
        autenticarAdministrador(empresaId);
    }

    @Test
    void fichaPorBodegaNodoUbicacionContenedorLoteYProducto() throws Exception {
        long producto = siguienteProducto();
        String z = "Z" + producto;
        JsonNode zona = enviar(post("/api/v1/estructura/nodos"), """
                {"bodegaId":%d,"tipo":"ZONA","segmento":"%s"}""".formatted(bodegaId, z), 201);
        JsonNode pasillo = enviar(post("/api/v1/estructura/nodos"), """
                {"bodegaId":%d,"padreId":%d,"tipo":"PASILLO","segmento":"1"}""".formatted(bodegaId, zona.path("id").asLong()), 201);
        long enPasillo = enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId":%d,"nodoId":%d,"codigo":"%s-A","nombre":"Hueco A"}"""
                .formatted(bodegaId, pasillo.path("id").asLong(), z), 201).path("id").asLong();

        LocalDate pronto = LocalDate.now().plusDays(10);
        JsonNode lineaA = recepcionarLote(producto, enPasillo, 8, "L-A" + producto, pronto);
        recepcionarLote(producto, ubicacionId, 5, "L-B" + producto, LocalDate.now().plusDays(400));
        long contenedor = lineaA.path("contenedorId").asLong();
        enviar(post("/api/v1/reservas"), """
                {"contenedorId":%d,"cantidadReservada":3,"tipoReferencia":"VENTA","referenciaId":%d}"""
                .formatted(contenedor, 7_000_000 + producto), 201);

        JsonNode bodega = consultar("codigo", "BOD-B-AL");
        assertEquals("BODEGA", bodega.at("/alcance/tipo").asText());

        JsonNode porZona = consultar("codigo", zona.path("codigoBarras").asText());
        assertEquals("ZONA", porZona.at("/alcance/tipo").asText());
        assertEquals("BODEGA", porZona.at("/alcance/ruta/0/tipo").asText());
        assertEquals(1, porZona.at("/totales/productos").asInt());
        assertDecimal(8, porZona.at("/totales/saldo"));
        assertDecimal(3, porZona.at("/totales/reservado"));
        assertDecimal(5, porZona.at("/totales/disponible"));
        assertEquals(1, porZona.at("/totales/vencimientos/CRITICO").asInt());
        assertEquals("CRITICO", porZona.at("/productos/contenido/0/lotes/0/semaforo").asText());
        assertEquals("PASILLO", porZona.at("/hijos/0/tipo").asText());
        assertDecimal(8, porZona.at("/hijos/0/saldo"));
        assertEquals(contenedor, porZona.at("/contenedores/contenido/0/contenedorId").asLong());
        assertEquals("RECEPCION", porZona.at("/ultimosMovimientos/0/tipo").asText());

        JsonNode porPasillo = consultar("codigo", pasillo.path("codigoBarras").asText());
        assertEquals("UBICACION", porPasillo.at("/hijos/0/tipo").asText());
        assertDecimal(8, porPasillo.at("/hijos/0/saldo"));

        assertDecimal(8, consultar("tipo", "UBICACION", enPasillo).at("/totales/saldo"));
        assertDecimal(8, consultar("tipo", "CONTENEDOR", contenedor).at("/totales/saldo"));

        JsonNode porProducto = consultar("tipo", "PRODUCTO", producto);
        assertDecimal(13, porProducto.at("/totales/saldo"));
        assertEquals(2, porProducto.at("/totales/lotes").asInt());
        assertEquals(2, porProducto.at("/productos/contenido/0/lotes").size());

        JsonNode porLote = consultar("codigo", porProducto.at("/productos/contenido/0/lotes/0/codigoBarras").asText());
        assertEquals("LOTE", porLote.at("/alcance/tipo").asText());
        assertDecimal(8, porLote.at("/totales/saldo"));

        org.mockito.Mockito.when(productoAdapter.describir(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anySet())).thenReturn(java.util.Map.of(producto,
                new com.exodia.inventario.infraestructura.integracion.ProductoAdapter.Ficha("SKU-A", "Aceite")));
        JsonNode pagina = enviar(get("/api/v1/existencias/alcance").param("tipo", "PRODUCTO")
                .param("id", Long.toString(producto)).param("tamano", "1").param("pagina", "1"), null, 200);
        assertEquals(1, pagina.at("/contenedores/contenido").size());
        assertEquals(2, pagina.at("/contenedores/totalElementos").asInt());
        assertEquals("SKU-A", pagina.at("/alcance/codigo").asText());
        assertEquals("Aceite", pagina.at("/alcance/nombre").asText());
    }

    @Test
    void loEnTransitoApareceEnLaBodegaDestino() throws Exception {
        long producto = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 9, "L-T" + producto, LocalDate.now().plusDays(50));
        long destino = enviar(post("/api/v1/bodegas"), """
                {"codigo":"DT%d","nombre":"Destino"}""".formatted(producto), 201).path("id").asLong();
        long traslado = enviar(post("/api/v1/transferencias"), """
                {"bodegaOrigenId":%d,"bodegaDestinoId":%d,"tipoTransferencia":"POR_PRODUCTO",
                "lineas":[{"productoId":%d,"unidadId":%d,"cantidadSolicitada":4}]}"""
                .formatted(bodegaId, destino, producto, unidadId), 201).path("id").asLong();
        enviar(patch("/api/v1/transferencias/{id}/confirmar", traslado), null, 200);
        enviar(patch("/api/v1/transferencias/{id}/despachar", traslado), null, 200);

        JsonNode ficha = consultar("tipo", "BODEGA", destino);
        assertDecimal(4, ficha.at("/totales/enTransito"));
        assertDecimal(0, ficha.at("/totales/saldo"));
        assertDecimal(5, consultar("tipo", "PRODUCTO", producto).at("/totales/saldo"));
    }

    @Test
    void unIdOCodigoAjenoEsNotFoundYSinDatosEsBadRequest() throws Exception {
        long producto = siguienteProducto();
        JsonNode linea = recepcionarLote(producto, ubicacionId, 2, "L-X" + producto, null);
        long lote = consultar("tipo", "PRODUCTO", producto).at("/productos/contenido/0/lotes/0/loteId").asLong();

        mockMvc.perform(get("/api/v1/existencias/alcance").header("Authorization", AUTORIZACION))
                .andExpect(status().isBadRequest());

        Empresa otra = empresaRepository.findAll().stream().filter(e -> "EB-AL-OTRA".equals(e.getCodigo())).findFirst()
                .orElseGet(() -> empresaRepository.save(Empresa.builder().codigo("EB-AL-OTRA").nombre("Otra").build()));
        autenticarEmpresa(otra.getId());
        try {
            for (String[] ajeno : new String[][]{{"BODEGA", "" + bodegaId}, {"UBICACION", "" + ubicacionId},
                    {"CONTENEDOR", linea.path("contenedorId").asText()}, {"LOTE", "" + lote},
                    {"PRODUCTO", "" + producto}}) {
                mockMvc.perform(get("/api/v1/existencias/alcance").param("tipo", ajeno[0]).param("id", ajeno[1])
                        .header("Authorization", AUTORIZACION)).andExpect(status().isNotFound());
            }
            mockMvc.perform(get("/api/v1/existencias/alcance").param("codigo", "BOD-B-AL")
                    .header("Authorization", AUTORIZACION)).andExpect(status().isNotFound());
            mockMvc.perform(get("/api/v1/lotes/{id}/trazabilidad", lote).header("Authorization", AUTORIZACION))
                    .andExpect(status().isNotFound());
            mockMvc.perform(get("/api/v1/etiquetas/lotes/{id}", lote).header("Authorization", AUTORIZACION))
                    .andExpect(status().isNotFound());
            mockMvc.perform(get("/api/v1/etiquetas/bodegas/{id}", bodegaId).header("Authorization", AUTORIZACION))
                    .andExpect(status().isNotFound());
        } finally {
            autenticarAdministrador(empresaId);
        }
    }

    @Test
    void etiquetasDeBodegaYLoteConAmbasSimbologias() throws Exception {
        long producto = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 2, "L-E" + producto, LocalDate.of(2031, 5, 4));
        long lote = consultar("tipo", "PRODUCTO", producto).at("/productos/contenido/0/lotes/0/loteId").asLong();

        JsonNode etiquetaLote = enviar(get("/api/v1/etiquetas/lotes/{id}", lote).param("simbologia", "QR"), null, 200);
        assertEquals(String.format("LOT-%08d", lote), etiquetaLote.path("codigoBarras").asText());
        assertTrue(etiquetaLote.path("zpl").asText().contains("^BQN"));
        String detalles = etiquetaLote.path("detalles").toString();
        assertTrue(detalles.contains("L-E" + producto) && detalles.contains("2031-05-04"));
        assertEquals("BOD-B-AL", enviar(get("/api/v1/etiquetas/bodegas/{id}", bodegaId), null, 200)
                .path("codigoBarras").asText());

        byte[] png = mockMvc.perform(get("/api/v1/etiquetas/bodegas/{id}/png", bodegaId).param("simbologia", "QR")
                .header("Authorization", AUTORIZACION)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(new byte[]{(byte) 0x89, 'P', 'N', 'G'}, java.util.Arrays.copyOf(png, 4));
        for (String formato : new String[]{"svg", "zpl"}) {
            mockMvc.perform(get("/api/v1/etiquetas/lotes/{id}/" + formato, lote).header("Authorization", AUTORIZACION))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/v1/bodegas").header("Authorization", AUTORIZACION)
                .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"B-AL\",\"nombre\":\"Repetida\"}"))
                .andExpect(status().is4xxClientError());
    }
}
