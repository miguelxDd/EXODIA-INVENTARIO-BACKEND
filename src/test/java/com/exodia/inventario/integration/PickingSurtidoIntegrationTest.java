package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class PickingSurtidoIntegrationTest extends EscenarioCoberturaBase {

    @org.junit.jupiter.api.BeforeEach
    void comoAdministrador() {
        autenticarAdministrador(empresa);
    }

    @Override
    protected long empresaDelEscenario() {
        return 7104L;
    }

    private String ruta(JsonNode orden) {
        return "/api/v1/picking/" + orden.get("id").asLong() + "/lineas/" + orden.at("/lineas/0/id").asLong()
                + "/surtidos";
    }

    private static String porContenedor(long contenedor, int cantidad) {
        return "{\"contenedorId\": %d, \"cantidad\": %d}".formatted(contenedor, cantidad);
    }

    @Test
    void surtePorEscaneoDejaLaOrdenParcialYElRepetidoNoDescuentaDosVeces() throws Exception {
        long producto = nuevoProducto();
        long primero = recibir(producto, unidad, ubicacion, 10);
        long segundo = recibir(producto, unidad, ubicacion, 10);
        JsonNode orden = crearPicking(producto, unidad, 6, null);
        String codigo = obtener("/api/v1/inventario/stock/consolidado?productoId=" + producto + "&codigoBarras=")
                .path("contenido").path(0).path("codigoBarras").asText("");
        String clave = UUID.randomUUID().toString();

        // FEFO/FIFO respetan el contenedor leido aunque no sea el primero en salir
        JsonNode parcial = datos(llamar(post(ruta(orden)), porContenedor(segundo, 2), clave), 200);
        JsonNode repetido = datos(llamar(post(ruta(orden)), porContenedor(segundo, 2), clave), 200);

        assertEquals("PARCIAL", parcial.get("estado").asText(), codigo);
        assertEquals(4.0, repetido.at("/lineas/0/cantidadPendiente").asDouble(), 0.0001);
        assertStock(segundo, 8);
        assertStock(primero, 10);
        datos(llamar(post(ruta(orden)), porContenedor(segundo, 3), clave), 409);
        datos(llamar(post(ruta(orden)), porContenedor(segundo, 1), null), 400);
        enviar(post(ruta(orden)), porContenedor(primero, 5), 400);
        enviar(patch("/api/v1/picking/" + orden.get("id").asLong() + "/ejecutar"), null, 400);

        JsonNode completa = enviar(post(ruta(orden)), porContenedor(primero, 4), 200);
        assertEquals("COMPLETADO", completa.get("estado").asText());
        assertEquals(2, completa.at("/lineas/0/asignaciones").size());
        enviar(post(ruta(orden)), porContenedor(primero, 1), 400);
    }

    @Test
    void rechazaElContenedorQueNoSirveDiciendoPorQue() throws Exception {
        long producto = nuevoProducto();
        long bueno = recibir(producto, unidad, ubicacion, 5);
        long deOtroProducto = recibir(nuevoProducto(), unidad, ubicacion, 5);
        long bloqueada = crearUbicacion(bodega, "GENERAL", false);
        long noVendible = recibir(producto, unidad, bloqueada, 5);
        long caja = crearUnidad("CJ");
        enviar(post("/api/v1/conversiones-unidad"), """
                {"unidadOrigenId": %d, "unidadDestinoId": %d, "factorConversion": 12, "tipoOperacion": "MULTIPLICAR"}
                """.formatted(caja, unidad), 201);
        long otraUnidad = recibir(producto, caja, ubicacion, 5);
        JsonNode orden = crearPicking(producto, unidad, 2, null);

        assertTrue(enviar(post(ruta(orden)), porContenedor(deOtroProducto, 1), 400)
                .get("mensaje").asText().contains("no coincide con producto"));
        assertTrue(enviar(post(ruta(orden)), porContenedor(noVendible, 1), 422)
                .get("mensaje").asText().contains("no permite picking"));
        assertTrue(enviar(post(ruta(orden)), porContenedor(otraUnidad, 1), 400)
                .get("mensaje").asText().contains("la línea pide"));
        enviar(post(ruta(orden)), "{\"codigoBarras\": \"NO-EXISTE\", \"cantidad\": 1}", 404);
        enviar(post(ruta(orden)), "{\"cantidad\": 1}", 400);
        assertStock(bueno, 5);
    }

    @Test
    void cerrarLiberaLasReservasYConservaLoSurtido() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 10);
        long referencia = nuevoProducto();
        enviar(post("/api/v1/reservas"), """
                {"contenedorId": %d, "cantidadReservada": 6, "tipoReferencia": "ORDEN_PRODUCCION", "referenciaId": %d}
                """.formatted(contenedor, referencia), 201);
        JsonNode orden = enviar(post("/api/v1/picking"), """
                {"bodegaId": %d, "tipoPicking": "GENERAL", "tipoReferencia": "ORDEN_PRODUCCION", "referenciaId": %d,
                 "lineas": [{"productoId": %d, "unidadId": %d, "cantidadSolicitada": 6}]}
                """.formatted(bodega, referencia, producto, unidad), 201);
        long id = orden.get("id").asLong();
        JsonNode reservas = obtener("/api/v1/picking/" + id + "/reservas");
        assertEquals(ubicacion, reservas.at("/0/ubicacionId").asLong());

        enviar(post(ruta(orden)), porContenedor(contenedor, 2), 200);
        JsonNode cerrada = enviar(patch("/api/v1/picking/" + id + "/cerrar"), "{\"motivo\": \"sin mas\"}", 200);
        enviar(patch("/api/v1/picking/" + id + "/cerrar"), null, 200);

        assertEquals("CERRADO", cerrada.get("estado").asText());
        assertEquals(0, obtener("/api/v1/picking/" + id + "/reservas").size());
        assertStock(contenedor, 8);
        enviar(post("/api/v1/reservas"), """
                {"contenedorId": %d, "cantidadReservada": 8, "tipoReferencia": "ORDEN_PRODUCCION", "referenciaId": %d}
                """.formatted(contenedor, nuevoProducto()), 201);
    }

    @Test
    void unPickingDeVentaParcialYaRegistraLaSalidaDeLaVenta() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 10);
        long ventaId = nuevoProducto();
        JsonNode orden = enviar(post("/api/v1/picking"), """
                {"bodegaId": %d, "tipoPicking": "ORDEN_VENTA", "tipoReferencia": "VENTA", "referenciaId": %d,
                 "lineas": [{"productoId": %d, "unidadId": %d, "cantidadSolicitada": 4}]}
                """.formatted(bodega, ventaId, producto, unidad), 201);

        enviar(post(ruta(orden)), porContenedor(contenedor, 1), 200);

        assertEquals(1.0, obtener("/api/v1/ventas-ajustes/salidas/" + ventaId).at("/lineas/0/cantidad").asDouble(),
                0.0001);
        enviar(post("/api/v1/ventas-ajustes"), """
                {"bodegaId": %d, "ventaId": %d, "lineas": [{"productoId": %d, "unidadId": %d, "cantidad": 4}]}
                """.formatted(bodega, ventaId, producto, unidad), 409);
        enviar(post(ruta(orden)), porContenedor(contenedor, 3), 200);
        assertStock(contenedor, 6);
    }

    @Test
    void dosEscaneosSimultaneosNoSurtenDeMas() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 10);
        JsonNode orden = crearPicking(producto, unidad, 3, null);
        Callable<MvcResult> escaneo = () -> llamar(post(ruta(orden)), porContenedor(contenedor, 3),
                UUID.randomUUID().toString());

        try (var hilos = Executors.newFixedThreadPool(2)) {
            var estados = hilos.invokeAll(java.util.List.of(escaneo, escaneo)).stream()
                    .map(f -> {
                        try {
                            return f.get().getResponse().getStatus();
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    }).sorted().toList();
            assertEquals(java.util.List.of(200, 400), estados);
        }
        assertStock(contenedor, 7);
    }

    @Test
    void otraEmpresaNoPuedeSurtirNiCerrar() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 5);
        JsonNode orden = crearPicking(producto, unidad, 2, null);
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (7105, 'COB-7105', 'Ajena') "
                + "ON CONFLICT DO NOTHING");
        autenticarEmpresa(7105L);
        empresa = 7105L;

        enviar(post(ruta(orden)), porContenedor(contenedor, 1), 404);
        enviar(patch("/api/v1/picking/" + orden.get("id").asLong() + "/cerrar"), null, 404);
        datos(llamar(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/v1/picking/" + orden.get("id").asLong() + "/reservas"), null, null), 404);
    }
}
