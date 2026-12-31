package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class LecturaEtiquetaIntegrationTest extends EscenarioBodegaIntegrationTest {

    @BeforeEach
    void setUp() {
        prepararEscenario("LE");
    }

    @Test
    void unaBodegaQueYaTraeElPrefijoNoLoDuplicaYSigueLeyendoLaEtiquetaAnterior() throws Exception {
        String creada = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/bodegas").header("Authorization", AUTORIZACION).contentType("application/json")
                        .content("{\"codigo\":\"BOD-SEC\",\"nombre\":\"Secundaria\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.datos.codigoBarras").value("BOD-SEC"))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(creada).at("/datos/id").asLong();
        for (String leido : new String[]{"BOD-SEC", "BOD-BOD-SEC"}) {
            mockMvc.perform(get("/api/v1/lecturas").param("codigo", leido).header("Authorization", AUTORIZACION))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.datos.tipo").value("BODEGA"))
                    .andExpect(jsonPath("$.datos.id").value(id));
        }
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/bodegas").header("Authorization", AUTORIZACION).contentType("application/json")
                        .content("{\"codigo\":\"SEC\",\"nombre\":\"Choca\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void resuelveCadaTipoDeCodigoDeLaEmpresaDeLaSesion() throws Exception {
        JsonNode recepcion = recepcionar("MANUAL", 800, 10);
        long contenedorId = recepcion.at("/lineas/0/contenedorId").asLong();
        String barcode = contenedorBarcode(contenedorId);

        mockMvc.perform(get("/api/v1/lecturas/{codigo}", barcode).header("Authorization", AUTORIZACION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.tipo").value("CONTENEDOR"))
                .andExpect(jsonPath("$.datos.id").value(contenedorId))
                .andExpect(jsonPath("$.datos.codigo").value(barcode))
                .andExpect(jsonPath("$.datos.descripcion").value("Contenedor " + barcode))
                .andExpect(jsonPath("$.datos.bodegaId").value(bodegaId))
                .andExpect(jsonPath("$.datos.productoId").value(800));
        mockMvc.perform(get("/api/v1/lecturas").param("codigo", recepcion.path("numeroRecepcion").asText())
                        .header("Authorization", AUTORIZACION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.tipo").value("RECEPCION"))
                .andExpect(jsonPath("$.datos.id").value(recepcion.path("id").asLong()));
        mockMvc.perform(get("/api/v1/lecturas/{codigo}", "U-LE").header("Authorization", AUTORIZACION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.tipo").value("UBICACION"))
                .andExpect(jsonPath("$.datos.id").value(ubicacionId));

        String conteo = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/conteos").header("Authorization", AUTORIZACION)
                        .contentType("application/json").content("{\"bodegaId\":%d}".formatted(bodegaId)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String numeroConteo = json.readTree(conteo).at("/datos/numeroConteo").asText();
        mockMvc.perform(get("/api/v1/lecturas").param("codigo", numeroConteo).header("Authorization", AUTORIZACION))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.tipo").value("CONTEO"));
    }

    @Test
    void unErrorSaleComoProblemDetailsConLosAliasYLaCorrelacion() throws Exception {
        mockMvc.perform(get("/api/v1/lecturas").param("codigo", "NO/EXISTE/1").header("Authorization", AUTORIZACION)
                        .header("X-Correlation-Id", "web-0001-inv"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(header().string("X-Correlation-Id", "web-0001-inv"))
                .andExpect(jsonPath("$.codigoError").isNotEmpty())
                .andExpect(jsonPath("$.codigo").isNotEmpty())
                .andExpect(jsonPath("$.exito").value(false))
                .andExpect(jsonPath("$.mensaje").isNotEmpty())
                .andExpect(jsonPath("$.correlacion").value("web-0001-inv"));
    }

    @Test
    void codigoDesconocidoOAjenoEsNotFound() throws Exception {
        JsonNode recepcion = recepcionar("MANUAL", 801, 3);
        String barcode = contenedorBarcode(recepcion.at("/lineas/0/contenedorId").asLong());
        mockMvc.perform(get("/api/v1/lecturas").param("codigo", "NO/EXISTE/1").header("Authorization", AUTORIZACION))
                .andExpect(status().isNotFound());

        Empresa otra = empresaRepository.findAll().stream().filter(e -> "EB-LE-OTRA".equals(e.getCodigo())).findFirst()
                .orElseGet(() -> empresaRepository.save(Empresa.builder().codigo("EB-LE-OTRA").nombre("Otra").build()));
        autenticarEmpresa(otra.getId());
        try {
            mockMvc.perform(get("/api/v1/lecturas/{codigo}", barcode).header("Authorization", AUTORIZACION))
                    .andExpect(status().isNotFound());
            mockMvc.perform(get("/api/v1/lecturas/{codigo}", "U-LE").header("Authorization", AUTORIZACION))
                    .andExpect(status().isNotFound());
        } finally {
            autenticarEmpresa(empresaId);
        }
    }

    @Test
    void etiquetaDeContenedorEntregaSvgConCodigoRealYPng() throws Exception {
        long contenedorId = recepcionar("MANUAL", 802, 7).at("/lineas/0/contenedorId").asLong();
        String barcode = contenedorBarcode(contenedorId);

        String svg = mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}/svg", contenedorId)
                        .header("Authorization", AUTORIZACION))
                .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(svg.contains(">" + barcode + "</text>"));
        assertTrue(svg.split("<rect").length > 20, "el SVG debe dibujar las barras del codigo");

        byte[] png = mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}/png", contenedorId)
                        .header("Authorization", AUTORIZACION))
                .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("image/png"))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(new byte[]{(byte) 0x89, 'P', 'N', 'G'}, java.util.Arrays.copyOf(png, 4));

        mockMvc.perform(get("/api/v1/etiquetas/ubicaciones/{id}/png", ubicacionId).header("Authorization", AUTORIZACION))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}/png", 99999999L).header("Authorization", AUTORIZACION))
                .andExpect(status().isNotFound());
    }

    private String contenedorBarcode(long contenedorId) throws Exception {
        String etiqueta = mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}", contenedorId)
                        .header("Authorization", AUTORIZACION))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(etiqueta).at("/datos/codigoBarras").asText();
    }
}
