package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@AutoConfigureMockMvc
abstract class EscenarioCoberturaBase extends BaseIntegrationTest {

    private static final AtomicLong PRODUCTOS = new AtomicLong(910_000);

    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;

    protected long empresa;
    protected long bodega;
    protected long ubicacion;
    protected long unidad;

    @BeforeEach
    void escenario() throws Exception {
        empresa = empresaDelEscenario();
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                empresa, "COB-" + empresa, "Empresa " + empresa);
        autenticarEmpresa(empresa);
        bodega = crearBodega();
        ubicacion = crearUbicacion(bodega, "GENERAL", true);
        unidad = crearUnidad("UN");
    }

    protected static MockHttpServletRequestBuilder post(String ruta) {
        return MockMvcRequestBuilders.post(ruta);
    }

    protected static MockHttpServletRequestBuilder patch(String ruta) {
        return MockMvcRequestBuilders.patch(ruta);
    }

    protected static String sufijo() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    protected static long nuevoProducto() {
        return PRODUCTOS.incrementAndGet();
    }

    protected org.springframework.test.web.servlet.MvcResult llamar(MockHttpServletRequestBuilder peticion,
                                                                    String cuerpo, String clave) throws Exception {
        peticion.header("Authorization", AUTORIZACION).header("X-Empresa-Id", empresa);
        if (clave != null) peticion.header("Idempotency-Key", clave);
        if (cuerpo != null) peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        peticion.with(solicitud -> {
            if (solicitud.getRequestURI().startsWith("/interno/")) {
                solicitud.removeHeader("Authorization");
                solicitud.addHeader("Authorization", "Bearer " + CanalDeCatalogo.token(empresa));
            }
            return solicitud;
        });
        return mockMvc.perform(peticion).andReturn();
    }

    protected JsonNode enviar(MockHttpServletRequestBuilder peticion, String cuerpo, int... esperados)
            throws Exception {
        return datos(llamar(peticion, cuerpo, UUID.randomUUID().toString()), esperados);
    }

    protected JsonNode datos(org.springframework.test.web.servlet.MvcResult resultado, int... esperados)
            throws Exception {
        String respuesta = resultado.getResponse().getContentAsString();
        int estado = resultado.getResponse().getStatus();
        assertTrue(Arrays.stream(esperados).anyMatch(e -> e == estado), estado + " " + respuesta);
        JsonNode arbol = json.readTree(respuesta);
        return estado < 300 ? arbol.path("datos") : arbol;
    }

    protected JsonNode obtener(String ruta) throws Exception {
        return datos(llamar(MockMvcRequestBuilders.get(ruta), null, null), 200);
    }

    protected long crearBodega() throws Exception {
        return enviar(post("/api/v1/bodegas"), """
                {"codigo": "B-%s", "nombre": "Bodega"}
                """.formatted(sufijo()), 201).get("id").asLong();
    }

    protected long crearUbicacion(long enBodega, String tipo, boolean permitePicking) throws Exception {
        return enviar(post("/api/v1/ubicaciones"), """
                {"bodegaId": %d, "codigo": "U-%s", "nombre": "Ubicacion", "tipoUbicacion": "%s", "permitePicking": %s}
                """.formatted(enBodega, sufijo(), tipo, permitePicking), 201).get("id").asLong();
    }

    protected long crearUnidad(String prefijo) throws Exception {
        String codigo = prefijo + "-" + sufijo().substring(0, 5);
        return enviar(post("/api/v1/unidades"), """
                {"codigo": "%s", "nombre": "%s", "abreviatura": "%s"}
                """.formatted(codigo, codigo, codigo), 201).get("id").asLong();
    }

    protected void unidadBaseDelCatalogo(long base) {
        org.mockito.Mockito.when(productoAdapter.unidadBase(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyLong())).thenReturn(base);
    }

    protected long recibir(long producto, long enUnidad, long enUbicacion, int cantidad) throws Exception {
        return enviar(post("/api/v1/recepciones"), """
                {"bodegaId": %d, "tipoRecepcion": "MANUAL", "lineas": [{"productoId": %d, "unidadId": %d,
                 "ubicacionId": %d, "cantidad": %d, "precioUnitario": 1.00}]}
                """.formatted(bodega, producto, enUnidad, enUbicacion, cantidad), 201)
                .at("/lineas/0/contenedorId").asLong();
    }

    protected String venta(long producto, long enUnidad, int cantidad) {
        return """
                {"bodegaId": %d, "ventaId": %d, "lineas": [{"productoId": %d, "unidadId": %d, "cantidad": %d}]}
                """.formatted(bodega, nuevoProducto(), producto, enUnidad, cantidad);
    }

    protected JsonNode crearPicking(long producto, long enUnidad, int cantidad, Long contenedor) throws Exception {
        return enviar(post("/api/v1/picking"), """
                {"bodegaId": %d, "tipoPicking": "GENERAL", "lineas": [{"productoId": %d, "unidadId": %d,
                 "cantidadSolicitada": %d, "contenedorId": %s}]}
                """.formatted(bodega, producto, enUnidad, cantidad, contenedor), 201);
    }

    protected void assertStock(long contenedor, double esperado) throws Exception {
        assertEquals(esperado, obtener("/api/v1/inventario/stock/contenedor/" + contenedor).asDouble(), 0.0001);
    }
}
