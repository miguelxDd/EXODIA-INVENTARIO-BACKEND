package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class EstructuraFisicaIntegrationTest extends EscenarioBodegaIntegrationTest {

    @BeforeEach
    void setUp() {
        prepararEscenario("ES");
    }

    private ResultActions enviar(MockHttpServletRequestBuilder peticion, String cuerpo) throws Exception {
        peticion.header("Authorization", AUTORIZACION);
        if (cuerpo != null) peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        return mockMvc.perform(peticion);
    }

    private JsonNode datos(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString()).path("datos");
    }

    private JsonNode nodo(String tipo, Long padreId, String segmento) throws Exception {
        String cuerpo = """
                {"bodegaId":%d,"padreId":%s,"tipo":"%s","segmento":"%s"}
                """.formatted(bodegaId, padreId, tipo, segmento);
        return datos(enviar(post("/api/v1/estructura/nodos"), cuerpo).andExpect(status().isCreated()));
    }

    private String unico(String base) {
        return base + Long.toString(System.nanoTime() % 100000, 36).toUpperCase();
    }

    @Test
    void componeCodigosDesdeLaRaizYAplicaLaPoliticaDeJerarquia() throws Exception {
        String z = unico("ZA");
        JsonNode zona = nodo("ZONA", null, z);
        assertEquals(z, zona.path("codigo").asText());
        assertEquals("B-ES-" + z, zona.path("codigoBarras").asText());

        JsonNode pasillo = nodo("PASILLO", zona.path("id").asLong(), "3");
        assertEquals(z + "-P3", pasillo.path("codigo").asText());
        JsonNode estante = nodo("ESTANTE", pasillo.path("id").asLong(), "E02");
        JsonNode nivel = nodo("NIVEL", estante.path("id").asLong(), "4");
        assertEquals(z + "-P3-E02-N4", nivel.path("codigo").asText());

        enviar(post("/api/v1/estructura/nodos"), """
                {"bodegaId":%d,"tipo":"NIVEL","segmento":"N1"}""".formatted(bodegaId))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigoError").value("INV-004"));
        enviar(post("/api/v1/estructura/nodos"), """
                {"bodegaId":%d,"padreId":%d,"tipo":"ZONA","segmento":"ZX"}""".formatted(bodegaId, pasillo.path("id").asLong()))
                .andExpect(status().isBadRequest());
        enviar(post("/api/v1/estructura/nodos"), """
                {"bodegaId":%d,"tipo":"ZONA","segmento":"%s"}""".formatted(bodegaId, z))
                .andExpect(status().isConflict());
    }

    @Test
    void arbolYDetalleResumenLoQueHayBajoElNodo() throws Exception {
        String z = unico("ZB");
        long zonaId = nodo("ZONA", null, z).path("id").asLong();
        long pasilloId = nodo("PASILLO", zonaId, "1").path("id").asLong();
        long estanteId = nodo("ESTANTE", pasilloId, "1").path("id").asLong();
        long nivelId = nodo("NIVEL", estanteId, "1").path("id").asLong();
        JsonNode ubicacion = datos(enviar(post("/api/v1/estructura/nodos/{id}/ubicaciones".replace("{id}", "" + nivelId)),
                "{\"posicion\":\"01\"}").andExpect(status().isCreated()));
        assertEquals(z + "-P1-E1-N1-01", ubicacion.path("codigo").asText());
        assertEquals("B-ES-" + z + "-P1-E1-N1-01", ubicacion.path("codigoBarras").asText());
        assertEquals(z, ubicacion.path("nodoCodigo").asText().split("-")[0]);
        assertEquals(z.substring(1), ubicacion.path("zona").asText());
        assertEquals("1", ubicacion.path("pasillo").asText());
        assertEquals("1", ubicacion.path("nivel").asText());

        long ubicacionNueva = ubicacion.path("id").asLong();
        String cuerpo = """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL","lineas":[{"productoId":910,"unidadId":%d,
                "ubicacionId":%d,"cantidad":12,"precioUnitario":3.00}]}
                """.formatted(bodegaId, unidadId, ubicacionNueva);
        enviar(post("/api/v1/recepciones").header("Idempotency-Key", java.util.UUID.randomUUID().toString()), cuerpo)
                .andExpect(status().isCreated());

        JsonNode detalle = datos(enviar(get("/api/v1/estructura/nodos/{id}", zonaId), null).andExpect(status().isOk()));
        assertEquals(3, detalle.at("/resumen/nodosDescendientes").asInt());
        assertEquals(1, detalle.at("/resumen/ubicaciones").asInt());
        assertEquals(1, detalle.at("/resumen/contenedores").asInt());
        assertEquals(12, detalle.at("/resumen/cantidad").asInt());
        assertTrue(detalle.path("ruta").asText().endsWith("Zona " + z));
        assertEquals(1, detalle.path("hijos").size());

        JsonNode arbol = datos(enviar(get("/api/v1/estructura/bodegas/{id}/arbol", bodegaId), null).andExpect(status().isOk()));
        JsonNode raiz = null;
        for (JsonNode r : arbol) if (z.equals(r.at("/nodo/codigo").asText())) raiz = r;
        assertEquals(pasilloId, raiz.at("/hijos/0/nodo/id").asLong());
        assertEquals(1, raiz.at("/hijos/0/hijos/0/hijos/0/ubicaciones").asInt());

        enviar(get("/api/v1/estructura/nodos/{id}/ubicaciones", zonaId), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.length()").value(1));
        enviar(get("/api/v1/estructura/nodos/{id}/ubicaciones", zonaId).param("descendientes", "false"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.length()").value(0));
    }

    @Test
    void editarExigeLaVersionYElCodigoCompuestoNoCambia() throws Exception {
        JsonNode zona = nodo("ZONA", null, unico("ZC"));
        long id = zona.path("id").asLong();
        long version = zona.path("version").asLong();

        JsonNode editado = datos(enviar(patch("/api/v1/estructura/nodos/{id}", id),
                "{\"version\":%d,\"nombre\":\"Frio\",\"orden\":5}".formatted(version)).andExpect(status().isOk()));
        assertEquals("Frio", editado.path("nombre").asText());
        assertEquals(zona.path("codigo").asText(), editado.path("codigo").asText());
        assertEquals(version + 1, editado.path("version").asLong());

        enviar(patch("/api/v1/estructura/nodos/{id}", id), "{\"version\":%d,\"nombre\":\"Otro\"}".formatted(version))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigoError").value("INV-008"));
        enviar(patch("/api/v1/estructura/nodos/{id}", id), "{\"nombre\":\"Sin version\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void desactivarSoloSinHijosUbicacionesNiExistencias() throws Exception {
        long zonaId = nodo("ZONA", null, unico("ZD")).path("id").asLong();
        long pasilloId = nodo("PASILLO", zonaId, "1").path("id").asLong();
        enviar(delete("/api/v1/estructura/nodos/{id}", zonaId), null)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigoError").value("INV-014"));

        long ubicacion = datos(enviar(post("/api/v1/estructura/nodos/{id}/ubicaciones".replace("{id}", "" + pasilloId)),
                "{\"codigo\":\"" + unico("UD") + "\"}").andExpect(status().isCreated())).path("id").asLong();
        enviar(delete("/api/v1/estructura/nodos/{id}", pasilloId), null).andExpect(status().isConflict());

        enviar(delete("/api/v1/ubicaciones/{id}/desactivar", ubicacion), null).andExpect(status().isNoContent());
        enviar(delete("/api/v1/estructura/nodos/{id}", pasilloId), null).andExpect(status().isNoContent());
        enviar(delete("/api/v1/estructura/nodos/{id}", zonaId), null).andExpect(status().isNoContent());
        enviar(get("/api/v1/estructura/nodos/{id}", zonaId), null).andExpect(jsonPath("$.datos.nodo.activo").value(false));
    }

    @Test
    void noSeDesactivaUnNodoConExistencias() throws Exception {
        long zonaId = nodo("ZONA", null, unico("ZE")).path("id").asLong();
        long ubicacion = datos(enviar(post("/api/v1/estructura/nodos/{id}/ubicaciones".replace("{id}", "" + zonaId)),
                "{\"posicion\":\"P1\"}").andExpect(status().isCreated())).path("id").asLong();
        enviar(post("/api/v1/recepciones").header("Idempotency-Key", java.util.UUID.randomUUID().toString()), """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL","lineas":[{"productoId":911,"unidadId":%d,
                "ubicacionId":%d,"cantidad":2,"precioUnitario":1.00}]}""".formatted(bodegaId, unidadId, ubicacion))
                .andExpect(status().isCreated());
        enviar(delete("/api/v1/estructura/nodos/{id}", zonaId), null)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("existencias")));
    }

    @Test
    void lecturasResuelvenCadaTipoDeNodoConSuRuta() throws Exception {
        String z = unico("ZF");
        JsonNode zona = nodo("ZONA", null, z);
        JsonNode pasillo = nodo("PASILLO", zona.path("id").asLong(), "7");
        JsonNode estante = nodo("ESTANTE", pasillo.path("id").asLong(), "1");
        JsonNode nivel = nodo("NIVEL", estante.path("id").asLong(), "2");
        for (var par : new Object[][]{{zona, "ZONA"}, {pasillo, "PASILLO"}, {estante, "ESTANTE"}, {nivel, "NIVEL"}}) {
            JsonNode n = (JsonNode) par[0];
            enviar(get("/api/v1/lecturas").param("codigo", n.path("codigoBarras").asText()), null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.datos.tipo").value(par[1]))
                    .andExpect(jsonPath("$.datos.id").value(n.path("id").asLong()))
                    .andExpect(jsonPath("$.datos.codigo").value(n.path("codigoBarras").asText()))
                    .andExpect(jsonPath("$.datos.bodegaId").value(bodegaId));
        }
        enviar(get("/api/v1/lecturas").param("codigo", nivel.path("codigoBarras").asText()), null)
                .andExpect(jsonPath("$.datos.descripcion").value("Bodega ES · Zona " + z + " · Pasillo P7 · Estante E1 · Nivel N2"));
    }

    @Test
    void elCodigoDeBarrasNoPuedeChocarConUbicacionesNiNodos() throws Exception {
        String codigoUbicacion = unico("UCH");
        enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId":%d,"codigo":"%s","nombre":"x"}""".formatted(bodegaId, codigoUbicacion)).andExpect(status().isCreated());
        enviar(post("/api/v1/estructura/nodos"), """
                {"bodegaId":%d,"tipo":"ZONA","segmento":"%s","codigoBarras":"%s"}"""
                .formatted(bodegaId, unico("ZG"), codigoUbicacion))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigoError").value("INV-014"));

        JsonNode zona = nodo("ZONA", null, unico("ZH"));
        enviar(post("/api/v1/estructura/nodos"), """
                {"bodegaId":%d,"tipo":"ZONA","segmento":"%s","codigoBarras":"%s"}"""
                .formatted(bodegaId, unico("ZI"), zona.path("codigoBarras").asText()))
                .andExpect(status().isConflict());
        enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId":%d,"codigo":"OTRA-%s","nombre":"x","codigoBarras":"%s"}"""
                .formatted(bodegaId, unico("U"), zona.path("codigoBarras").asText()))
                .andExpect(status().isConflict());

        long editable = nodo("ZONA", null, unico("ZJ")).path("id").asLong();
        long version = datos(enviar(get("/api/v1/estructura/nodos/{id}", editable), null)).at("/nodo/version").asLong();
        enviar(patch("/api/v1/estructura/nodos/{id}", editable), "{\"version\":%d,\"codigoBarras\":\"%s\"}"
                .formatted(version, codigoUbicacion)).andExpect(status().isConflict());
    }

    @Test
    void ubicacionConRutaEnTextoBuscaOCreaLosNodos() throws Exception {
        String zona = unico("T");
        String cuerpo = """
                {"bodegaId":%d,"codigo":"%s","nombre":"Texto","zona":"%s","pasillo":"01","estante":"02","nivel":"3","crearNodos":true}""";
        JsonNode primera = datos(enviar(post("/api/v1/ubicaciones"),
                cuerpo.formatted(bodegaId, unico("UT1"), zona)).andExpect(status().isCreated()));
        JsonNode segunda = datos(enviar(post("/api/v1/ubicaciones"),
                cuerpo.formatted(bodegaId, unico("UT2"), zona)).andExpect(status().isCreated()));
        assertEquals(primera.path("nodoId").asLong(), segunda.path("nodoId").asLong());
        assertEquals("Z" + zona + "-P01-E02-N3", primera.path("nodoCodigo").asText());
        assertEquals("01", primera.path("pasillo").asText());

        JsonNode nivel = datos(enviar(get("/api/v1/estructura/nodos/{id}", primera.path("nodoId").asLong()), null));
        assertEquals("NIVEL", nivel.at("/nodo/tipo").asText());
        assertEquals(4, nivel.path("cadena").size());
        assertEquals(2, nivel.at("/resumen/ubicaciones").asInt());
    }

    @Test
    void ubicacionConNodoDeOtraBodegaOInexistenteSeRechaza() throws Exception {
        JsonNode zona = nodo("ZONA", null, unico("ZK"));
        Bodega otra = bodegaRepository.save(Bodega.builder().empresa(empresaRepository.findById(empresaId).orElseThrow())
                .codigo(unico("BX")).nombre("Otra").build());
        enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId":%d,"codigo":"%s","nombre":"x","nodoId":%d}""".formatted(otra.getId(), unico("UK"), zona.path("id").asLong()))
                .andExpect(status().isBadRequest());
        enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId":%d,"codigo":"%s","nombre":"x","nodoId":99999999}""".formatted(bodegaId, unico("UL")))
                .andExpect(status().isNotFound());
    }

    @Test
    void otraEmpresaNoVeNiTocaLaEstructura() throws Exception {
        JsonNode zona = nodo("ZONA", null, unico("ZL"));
        long id = zona.path("id").asLong();
        Empresa otra = empresaRepository.findAll().stream().filter(e -> "EB-ES-OTRA".equals(e.getCodigo())).findFirst()
                .orElseGet(() -> empresaRepository.save(Empresa.builder().codigo("EB-ES-OTRA").nombre("Otra").build()));
        autenticarEmpresa(otra.getId());
        try {
            enviar(get("/api/v1/estructura/nodos/{id}", id), null).andExpect(status().isNotFound());
            enviar(get("/api/v1/estructura/nodos/{id}/ubicaciones", id), null).andExpect(status().isNotFound());
            enviar(get("/api/v1/estructura/bodegas/{id}/arbol", bodegaId), null).andExpect(status().isNotFound());
            enviar(patch("/api/v1/estructura/nodos/{id}", id), "{\"version\":0,\"nombre\":\"x\"}").andExpect(status().isNotFound());
            enviar(delete("/api/v1/estructura/nodos/{id}", id), null).andExpect(status().isNotFound());
            enviar(post("/api/v1/estructura/nodos/{id}/ubicaciones".replace("{id}", "" + id)), "{\"posicion\":\"1\"}")
                    .andExpect(status().isNotFound());
            enviar(post("/api/v1/estructura/nodos"), """
                    {"bodegaId":%d,"tipo":"ZONA","segmento":"ZZ"}""".formatted(bodegaId)).andExpect(status().isNotFound());
            enviar(get("/api/v1/lecturas").param("codigo", zona.path("codigoBarras").asText()), null)
                    .andExpect(status().isNotFound());
            enviar(get("/api/v1/etiquetas/nodos/{id}", id), null).andExpect(status().isNotFound());
            enviar(post("/api/v1/etiquetas/lotes/zpl"), "{\"nodoIds\":[%d]}".formatted(id)).andExpect(status().isNotFound());
        } finally {
            autenticarEmpresa(empresaId);
        }
    }

    @Test
    void etiquetasDeNodoEnSvgPngZplYQr() throws Exception {
        String z = unico("ZM");
        JsonNode zona = nodo("ZONA", null, z);
        JsonNode pasillo = nodo("PASILLO", zona.path("id").asLong(), "5");
        long id = pasillo.path("id").asLong();
        String barras = pasillo.path("codigoBarras").asText();

        String svg = enviar(get("/api/v1/etiquetas/nodos/{id}/svg", id), null).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml")).andReturn().getResponse().getContentAsString();
        assertTrue(svg.contains(">" + barras + "</text>"));
        assertTrue(svg.contains("Pasillo: P5"));
        String svgQr = enviar(get("/api/v1/etiquetas/nodos/{id}/svg", id).param("simbologia", "QR"), null)
                .andReturn().getResponse().getContentAsString();
        assertTrue(svgQr.contains(">" + barras + "</text>"));
        assertFalse(svg.equals(svgQr));

        byte[] png = enviar(get("/api/v1/etiquetas/nodos/{id}/png", id).param("simbologia", "QR"), null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(new byte[]{(byte) 0x89, 'P', 'N', 'G'}, java.util.Arrays.copyOf(png, 4));

        String zpl = enviar(get("/api/v1/etiquetas/nodos/{id}/zpl", id), null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(zpl.contains("^BCN") && zpl.contains("^FD" + barras + "^FS") && zpl.contains("^FD" + z + "-P5^FS"));
        String zplQr = enviar(get("/api/v1/etiquetas/nodos/{id}/zpl", id).param("simbologia", "QR"), null)
                .andReturn().getResponse().getContentAsString();
        assertTrue(zplQr.contains("^BQN") && zplQr.contains("^FDQA," + barras + "^FS"));

        enviar(get("/api/v1/etiquetas/nodos/{id}", id).param("simbologia", "QR"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.simbologia").value("QR")).andExpect(jsonPath("$.datos.tipoEtiqueta").value("PASILLO"));
        enviar(get("/api/v1/etiquetas/nodos/{id}", id).param("simbologia", "EAN_13"), null).andExpect(status().isBadRequest());
        enviar(get("/api/v1/etiquetas/ubicaciones/{id}/zpl", ubicacionId).param("simbologia", "QR"), null)
                .andExpect(status().isOk());
        enviar(get("/api/v1/etiquetas/ubicaciones/{id}/png", ubicacionId).param("simbologia", "QR"), null)
                .andExpect(status().isOk());
        long contenedorId = recepcionar("MANUAL", 912, 1).at("/lineas/0/contenedorId").asLong();
        enviar(get("/api/v1/etiquetas/contenedores/{id}/svg", contenedorId).param("simbologia", "QR"), null)
                .andExpect(status().isOk());
    }

    @Test
    void loteZplPorIdsOPorRaizConTope() throws Exception {
        String z = unico("ZN");
        JsonNode zona = nodo("ZONA", null, z);
        long zonaId = zona.path("id").asLong();
        long pasilloId = nodo("PASILLO", zonaId, "1").path("id").asLong();
        long ubicacion = datos(enviar(post("/api/v1/estructura/nodos/{id}/ubicaciones".replace("{id}", "" + pasilloId)),
                "{\"posicion\":\"01\"}").andExpect(status().isCreated())).path("id").asLong();

        String porRaiz = enviar(post("/api/v1/etiquetas/lotes/zpl"), "{\"raizNodoId\":%d,\"simbologia\":\"QR\"}".formatted(zonaId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(3, porRaiz.split("\\^XA", -1).length - 1);
        assertEquals(3, porRaiz.split("\\^BQN", -1).length - 1);

        String soloNodos = enviar(post("/api/v1/etiquetas/lotes/zpl"),
                "{\"raizNodoId\":%d,\"incluirUbicaciones\":false}".formatted(zonaId)).andReturn().getResponse().getContentAsString();
        assertEquals(2, soloNodos.split("\\^XA", -1).length - 1);

        String porIds = enviar(post("/api/v1/etiquetas/lotes/zpl"),
                "{\"nodoIds\":[%d,%d,%d],\"ubicacionIds\":[%d]}".formatted(zonaId, pasilloId, zonaId, ubicacion))
                .andReturn().getResponse().getContentAsString();
        assertEquals(3, porIds.split("\\^XA", -1).length - 1);

        enviar(post("/api/v1/etiquetas/lotes/zpl"), "{}").andExpect(status().isBadRequest());
        enviar(post("/api/v1/etiquetas/lotes/zpl"), "{\"nodoIds\":[99999999]}").andExpect(status().isNotFound());
        String muchos = java.util.stream.LongStream.rangeClosed(1, 501).mapToObj(Long::toString)
                .collect(java.util.stream.Collectors.joining(","));
        enviar(post("/api/v1/etiquetas/lotes/zpl"), "{\"nodoIds\":[" + muchos + "]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("500")));
    }
}
