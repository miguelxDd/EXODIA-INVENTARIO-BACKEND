package com.exodia.inventario.integration;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class VentaRealIntegrationTest extends EscenarioCoberturaBase {

    @org.junit.jupiter.api.BeforeEach
    void comoAdministrador() {
        autenticarAdministrador(empresa);
    }

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.exodia.sesion.servicio.TokensServicio tokens;

    @org.junit.jupiter.api.BeforeEach
    void tokenDeServicio() {
        org.mockito.Mockito.when(tokens.obtener(org.mockito.ArgumentMatchers.any())).thenReturn("de-servicio");
    }

    private record Venta(long empresa, String cuerpo) {}

    private static final Map<String, Venta> VENTAS = new ConcurrentHashMap<>();
    private static final java.util.List<String> DEVOLUCIONES = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.concurrent.atomic.AtomicInteger ESTADO_DEVOLUCION =
            new java.util.concurrent.atomic.AtomicInteger(200);
    private static final HttpServer SERVIDOR = servidor();

    @org.springframework.beans.factory.annotation.Autowired
    private com.exodia.inventario.aplicacion.comando.salida.ViaPickingVenta viaVenta;

    private static HttpServer servidor() {
        try {
            var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servidor.createContext("/interno/v1/ventas/", peticion -> {
                String ruta = peticion.getRequestURI().getPath();
                if (ruta.contains("/devoluciones/recepcion")) {
                    String recibido = new String(peticion.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    DEVOLUCIONES.add(ruta + " " + recibido);
                    int estado = ESTADO_DEVOLUCION.get();
                    byte[] datos = (estado == 200
                            ? "{\"exito\":true,\"datos\":{\"aplica\":true,\"numero\":\"DC-000001\"}}"
                            : "{\"exito\":false,\"mensaje\":\"La venta no tiene una devolución aprobada\"}")
                            .getBytes(StandardCharsets.UTF_8);
                    peticion.getResponseHeaders().add("Content-Type", "application/json");
                    peticion.sendResponseHeaders(estado, datos.length);
                    peticion.getResponseBody().write(datos);
                    peticion.close();
                    return;
                }
                Venta venta = VENTAS.get(ruta.substring(ruta.lastIndexOf('/') + 1));
                boolean propia = venta != null
                        && String.valueOf(venta.empresa()).equals(peticion.getRequestHeaders().getFirst("X-Empresa-Id"));
                byte[] cuerpo = (propia ? venta.cuerpo() : "{\"exito\": false, \"mensaje\": \"No existe\"}")
                        .getBytes(StandardCharsets.UTF_8);
                peticion.getResponseHeaders().add("Content-Type", "application/json");
                peticion.sendResponseHeaders(propia ? 200 : 404, cuerpo.length);
                peticion.getResponseBody().write(cuerpo);
                peticion.close();
            });
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void apagar() {
        SERVIDOR.stop(0);
    }

    @DynamicPropertySource
    static void ventasReales(DynamicPropertyRegistry propiedades) {
        propiedades.add("inventario.ventas.adaptador", () -> "rest");
        propiedades.add("VENTAS_BASE_URL", () -> "http://127.0.0.1:" + SERVIDOR.getAddress().getPort());
    }

    @Override
    protected long empresaDelEscenario() {
        return 7108L;
    }

    private long publicar(long deEmpresa, String estado, long producto, int cantidad) {
        long id = nuevoProducto();
        VENTAS.put(String.valueOf(id), new Venta(deEmpresa, """
                {"exito": true, "datos": {"id": %d, "numero": "VE-%d", "estado": "%s", "bodegaId": %d,
                 "lineas": [{"productoId": %d, "unidadId": %d, "cantidad": %d.0000}]}}
                """.formatted(id, id, estado, bodega, producto, unidad, cantidad)));
        return id;
    }

    private String salida(long ventaId, long producto, int cantidad) {
        return """
                {"bodegaId": %d, "ventaId": %d, "lineas": [{"productoId": %d, "unidadId": %d, "cantidad": %d}]}
                """.formatted(bodega, ventaId, producto, unidad, cantidad);
    }

    @Test
    void soloDescuentaContraUnaVentaConfirmadaQueCuadra() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 10);

        enviar(post("/api/v1/ventas-ajustes"), salida(nuevoProducto(), producto, 2), 404);
        long distinta = publicar(empresa, "CONFIRMADA", producto, 3);
        assertTrue(enviar(post("/api/v1/ventas-ajustes"), salida(distinta, producto, 2), 409)
                .get("mensaje").asText().contains("no cuadra"));
        long borrador = publicar(empresa, "BORRADOR", producto, 2);
        enviar(post("/api/v1/ventas-ajustes"), salida(borrador, producto, 2), 409);
        long ajena = publicar(999_999L, "CONFIRMADA", producto, 2);
        enviar(post("/api/v1/ventas-ajustes"), salida(ajena, producto, 2), 404);
        assertStock(contenedor, 10);

        long correcta = publicar(empresa, "CONFIRMADA", producto, 2);
        enviar(post("/api/v1/ventas-ajustes"), salida(correcta, producto, 2), 201);
        assertStock(contenedor, 8);
    }

    private long publicarLineas(String lineas) {
        long id = nuevoProducto();
        VENTAS.put(String.valueOf(id), new Venta(empresa, """
                {"exito": true, "datos": {"id": %d, "numero": "VE-%d", "estado": "CONFIRMADA", "bodegaId": %d,
                 "lineas": [%s]}}
                """.formatted(id, id, bodega, lineas)));
        return id;
    }

    @Test
    void laVentaPorPresentacionSeComparaEnUnidadBase() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 50);
        long venta = publicarLineas("""
                {"productoId": %d, "unidadId": null, "presentacionId": 7, "cantidad": 3.0000, "factor": 10,
                 "cantidadBase": 30.000000, "unidadBaseId": %d}""".formatted(producto, unidad));

        assertTrue(enviar(post("/api/v1/ventas-ajustes"), salida(venta, producto, 3), 409)
                .get("mensaje").asText().contains("vendido 30 y pedido 3"));
        enviar(post("/api/v1/ventas-ajustes"), salida(venta, producto, 30), 201);
        assertStock(contenedor, 20);
    }

    @Test
    void unKitSaleConSusComponentesCongeladosEnUnidadBase() throws Exception {
        long tornillo = nuevoProducto();
        long contenedor = recibir(tornillo, unidad, ubicacion, 10);
        long kit = nuevoProducto();
        long venta = publicarLineas("""
                {"productoId": %d, "unidadId": %d, "cantidad": 2, "cantidadBase": 2, "unidadBaseId": %d,
                 "componentes": [{"productoId": %d, "unidadBaseId": %d, "cantidadBase": 6, "unidadId": %d,
                                  "cantidad": 6}]}""".formatted(kit, unidad, unidad, tornillo, unidad, unidad));

        enviar(post("/api/v1/ventas-ajustes"), salida(venta, kit, 2), 409);
        enviar(post("/api/v1/ventas-ajustes"), salida(venta, tornillo, 6), 201);
        assertStock(contenedor, 4);
    }

    @Test
    void elPickingDeVentaTambienSeValida() throws Exception {
        long producto = nuevoProducto();
        recibir(producto, unidad, ubicacion, 10);
        long venta = publicar(empresa, "CONFIRMADA", producto, 2);
        String orden = """
                {"bodegaId": %d, "tipoPicking": "ORDEN_VENTA", "tipoReferencia": "VENTA", "referenciaId": %d,
                 "lineas": [{"productoId": %d, "unidadId": %d, "cantidadSolicitada": %d}]}
                """;

        enviar(post("/api/v1/picking"), orden.formatted(bodega, venta, producto, unidad, 5), 409);
        long id = enviar(post("/api/v1/picking"), orden.formatted(bodega, venta, producto, unidad, 2), 201)
                .get("id").asLong();
        VENTAS.remove(String.valueOf(venta));
        enviar(patch("/api/v1/picking/" + id + "/ejecutar"), null, 404);
    }

    @Test
    void laDevolucionDeUnaVentaSeRegistraEnVentasYSinAprobacionNoEntra() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 10);
        long venta = publicar(empresa, "CONFIRMADA", producto, 4);
        enviar(post("/api/v1/ventas-ajustes"), salida(venta, producto, 4), 201);
        String devolucion = """
                {"bodegaId": %d, "tipoRecepcion": "DEVOLUCION", "referenciaOrigenId": %d,
                 "lineas": [{"productoId": %d, "unidadId": %d, "ubicacionId": %d, "cantidad": 4, "cantidadMerma": 1}]}
                """.formatted(bodega, venta, producto, unidad, ubicacion);
        DEVOLUCIONES.clear();
        ESTADO_DEVOLUCION.set(409);

        assertTrue(enviar(post("/api/v1/recepciones"), devolucion, 400, 409, 422)
                .get("mensaje").asText().contains("devolución aprobada"));
        assertStock(contenedor, 6);

        ESTADO_DEVOLUCION.set(200);
        DEVOLUCIONES.clear();
        long nuevo = enviar(post("/api/v1/recepciones"), devolucion, 201).at("/lineas/0/contenedorId").asLong();

        assertStock(nuevo, 3);
        assertStock(contenedor, 6);
        org.junit.jupiter.api.Assertions.assertEquals(2, DEVOLUCIONES.size(), DEVOLUCIONES.toString());
        assertTrue(DEVOLUCIONES.get(0).contains("\"referencia\":\"inv:"));
        assertTrue(DEVOLUCIONES.get(1).startsWith("/interno/v1/ventas/" + venta + "/devoluciones/recepcion/confirmar"));
    }

    @Test
    void sinHabilitarElPickingDeVentaLaSalidaSoloSePideDesdeVentas() throws Exception {
        long producto = nuevoProducto();
        recibir(producto, unidad, ubicacion, 10);
        long venta = publicar(empresa, "CONFIRMADA", producto, 2);
        org.springframework.test.util.ReflectionTestUtils.setField(viaVenta, "habilitada", false);
        try {
            assertTrue(enviar(post("/api/v1/picking"), """
                    {"bodegaId": %d, "tipoPicking": "ORDEN_VENTA", "tipoReferencia": "VENTA", "referenciaId": %d,
                     "lineas": [{"productoId": %d, "unidadId": %d, "cantidadSolicitada": 2}]}
                    """.formatted(bodega, venta, producto, unidad), 400, 409, 422)
                    .get("mensaje").asText().contains("desde Ventas"));
        } finally {
            org.springframework.test.util.ReflectionTestUtils.setField(viaVenta, "habilitada", true);
        }
    }
}
