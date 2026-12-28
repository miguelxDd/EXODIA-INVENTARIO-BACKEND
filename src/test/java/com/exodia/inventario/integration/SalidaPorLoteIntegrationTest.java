package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@Tag("integration")
class SalidaPorLoteIntegrationTest extends EscenarioLotesIntegrationTest {

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcDePolitica;

    @BeforeEach
    void setUp() throws Exception {
        prepararEscenario("SL");
        autenticarAdministrador(empresaId);
        politica("FEFO");
    }

    private void politica(String politica) throws Exception {
        enviar(patch("/api/v1/configuracion-empresa"), "{}", 200);
        // MANUAL ya no se elige por la API: solo la conserva quien la tenía.
        jdbcDePolitica.update("UPDATE inv_configuracion_empresa SET politica_salida = ? WHERE empresa_id = ?",
                politica, empresaId);
    }

    private String venta(long ventaId, String... lineas) {
        return "{\"bodegaId\":%d,\"ventaId\":%d,\"lineas\":[%s]}".formatted(bodegaId, ventaId, String.join(",", lineas));
    }

    private String linea(long producto, int cantidad, long lineaId, String extra) {
        return "{\"productoId\":%d,\"unidadId\":%d,\"cantidad\":%d,\"referenciaLineaId\":%d%s}"
                .formatted(producto, unidadId, cantidad, lineaId, extra);
    }

    private JsonNode despachar(long ventaId, String... lineas) throws Exception {
        return enviar(post("/api/v1/ventas-ajustes"), venta(ventaId, lineas), 201);
    }

    private long loteDe(long contenedorId) throws Exception {
        return consultar("tipo", "CONTENEDOR", contenedorId).at("/contenedores/contenido/0/loteId").asLong();
    }

    @Test
    void sinLoteRigeFefoYDevuelveLasAsignacionesQueSumanLaLinea() throws Exception {
        long producto = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 10, "TARDE" + producto, LocalDate.now().plusDays(300));
        recepcionarLote(producto, ubicacionId, 4, "PRONTO" + producto, LocalDate.now().plusDays(20));
        long venta = siguienteVenta();

        JsonNode asignaciones = despachar(venta, linea(producto, 6, 1, "")).path("asignaciones");
        assertEquals(2, asignaciones.size());
        assertEquals("PRONTO" + producto, asignaciones.at("/0/numeroLote").asText());
        assertDecimal(4, asignaciones.at("/0/cantidad"));
        assertDecimal(2, asignaciones.at("/1/cantidad"));
        assertEquals(1, asignaciones.at("/1/referenciaLineaId").asLong());
        assertEquals(unidadId.longValue(), asignaciones.at("/1/unidadId").asLong());
        assertTrue(asignaciones.at("/1/codigoContenedor").asText().length() > 0);

        JsonNode repetida = despachar(venta, linea(producto, 6, 1, ""));
        assertEquals(asignaciones, repetida.path("asignaciones"));
        assertDecimal(8, consultar("tipo", "PRODUCTO", producto).at("/totales/saldo"));
    }

    @Test
    void unLotePedidoSeRespetaYSiNoAlcanzaNoDescuentaNada() throws Exception {
        long producto = siguienteProducto();
        long otro = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 10, "A" + producto, LocalDate.now().plusDays(30));
        long contenedorB = recepcionarLote(producto, ubicacionId, 3, "B" + producto, LocalDate.now().plusDays(90))
                .path("contenedorId").asLong();
        recepcionarLote(otro, ubicacionId, 5, "O" + otro, null);
        long loteB = loteDe(contenedorB);

        JsonNode error = cuerpoDe(post("/api/v1/ventas-ajustes"), venta(siguienteVenta(),
                linea(otro, 5, 1, ""), linea(producto, 4, 2, ",\"numeroLote\":\"B" + producto + "\"")), 422);
        assertEquals("INV-015", error.path("codigoError").asText());
        assertTrue(error.path("mensaje").asText().contains("B" + producto), error.toString());
        assertDecimal(13, consultar("tipo", "PRODUCTO", producto).at("/totales/saldo"));
        assertDecimal(5, consultar("tipo", "PRODUCTO", otro).at("/totales/saldo"));

        JsonNode asignaciones = despachar(siguienteVenta(), linea(producto, 3, 2, ",\"loteId\":" + loteB))
                .path("asignaciones");
        assertEquals(1, asignaciones.size());
        assertEquals(loteB, asignaciones.at("/0/loteId").asLong());
        assertDecimal(10, consultar("tipo", "PRODUCTO", producto).at("/totales/saldo"));
    }

    @Test
    void laLineaConLoteSeAsignaAntesQueLaLineaLibreDelMismoProducto() throws Exception {
        long producto = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 5, "A" + producto, LocalDate.now().plusDays(30));
        recepcionarLote(producto, ubicacionId, 5, "B" + producto, LocalDate.now().plusDays(90));

        JsonNode asignaciones = despachar(siguienteVenta(), linea(producto, 5, 1, ""),
                linea(producto, 5, 2, ",\"numeroLote\":\"A" + producto + "\"")).path("asignaciones");
        for (JsonNode a : asignaciones) {
            assertEquals((a.path("referenciaLineaId").asLong() == 2 ? "A" : "B") + producto, a.path("numeroLote").asText());
        }
    }

    @Test
    void politicaManualAdmiteLoteOContenedorYSinEllosDaUnErrorEstable() throws Exception {
        long producto = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 5, "M" + producto, null);
        long segundo = recepcionarLote(producto, ubicacionId, 5, "N" + producto, null).path("contenedorId").asLong();
        politica("MANUAL");

        JsonNode error = cuerpoDe(post("/api/v1/ventas-ajustes"),
                venta(siguienteVenta(), linea(producto, 1, 1, "")), 400);
        assertEquals("INV-016", error.path("codigoError").asText());
        assertEquals("La política de salida es MANUAL: indica el contenedor o el lote del producto " + producto,
                error.path("mensaje").asText());

        assertEquals("N" + producto, despachar(siguienteVenta(),
                linea(producto, 2, 1, ",\"numeroLote\":\"N" + producto + "\"")).at("/asignaciones/0/numeroLote").asText());
        assertEquals(segundo, despachar(siguienteVenta(), linea(producto, 1, 1, ",\"contenedorId\":" + segundo))
                .at("/asignaciones/0/contenedorId").asLong());
        politica("FEFO");
    }

    @Test
    void respetaReservasAjenasYConsumeLasDeLaPropiaVenta() throws Exception {
        long producto = siguienteProducto();
        long contenedor = recepcionarLote(producto, ubicacionId, 10, "R" + producto, null).path("contenedorId").asLong();
        long venta = siguienteVenta();
        long otraVenta = siguienteVenta();
        long propia = enviar(post("/api/v1/reservas"), reserva(contenedor, 4, venta), 201).path("id").asLong();
        enviar(post("/api/v1/reservas"), reserva(contenedor, 5, otraVenta), 201);

        cuerpoDe(post("/api/v1/ventas-ajustes"), venta(venta, linea(producto, 6, 1, "")), 422);
        despachar(venta, linea(producto, 3, 1, ""));

        assertEquals("CANCELADA", enviar(get("/api/v1/reservas/{id}", propia), null, 200).path("estado").asText());
        JsonNode ficha = consultar("tipo", "CONTENEDOR", contenedor);
        assertDecimal(7, ficha.at("/totales/saldo"));
        assertDecimal(5, ficha.at("/totales/reservado"));
    }

    private String reserva(long contenedor, int cantidad, long venta) {
        return "{\"contenedorId\":%d,\"cantidadReservada\":%d,\"tipoReferencia\":\"VENTA\",\"referenciaId\":%d}"
                .formatted(contenedor, cantidad, venta);
    }

    @Test
    void noVendeLotesEnCuarentenaNiVencidos() throws Exception {
        long producto = siguienteProducto();
        long cuarentena = recepcionarLote(producto, ubicacionId, 5, "Q" + producto, LocalDate.now().plusDays(5))
                .path("contenedorId").asLong();
        recepcionarLote(producto, ubicacionId, 5, "V" + producto, LocalDate.now().minusDays(1));
        recepcionarLote(producto, ubicacionId, 5, "OK" + producto, LocalDate.now().plusDays(60));
        enviar(patch("/api/v1/lotes/{id}", loteDe(cuarentena)), "{\"estado\":\"CUARENTENA\"}", 200);

        assertEquals("OK" + producto, despachar(siguienteVenta(), linea(producto, 5, 1, ""))
                .at("/asignaciones/0/numeroLote").asText());
        JsonNode error = cuerpoDe(post("/api/v1/ventas-ajustes"), venta(siguienteVenta(),
                linea(producto, 1, 1, ",\"numeroLote\":\"V" + producto + "\"")), 422);
        assertTrue(error.path("mensaje").asText().contains("vencio"), error.toString());
        assertDecimal(10, consultar("tipo", "PRODUCTO", producto).at("/totales/noDisponible"));
    }

    @Test
    void dosVentasSimultaneasNoSobregiranElLote() throws Exception {
        long producto = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 5, "C" + producto, null);
        var intentos = java.util.stream.Stream.of(siguienteVenta(), siguienteVenta())
                .map(venta -> CompletableFuture.supplyAsync(() -> {
                    try {
                        return mockMvc.perform(post("/api/v1/ventas-ajustes").header("Authorization", AUTORIZACION)
                                        .contentType("application/json").content(venta(venta, linea(producto, 4, 1, ""))))
                                .andReturn().getResponse().getStatus();
                    } catch (Exception e) {
                        throw new IllegalStateException(e);
                    }
                })).toList();
        var estados = intentos.stream().map(CompletableFuture::join).sorted().toList();
        assertEquals(java.util.List.of(201, 422), estados);
        assertDecimal(1, consultar("tipo", "PRODUCTO", producto).at("/totales/saldo"));
    }

    @Test
    void trazabilidadCuentaOrigenUbicacionMovimientosYVentas() throws Exception {
        long producto = siguienteProducto();
        long contenedor = recepcionarLote(producto, ubicacionId, 10, "T" + producto, LocalDate.now().plusDays(100))
                .path("contenedorId").asLong();
        long venta = siguienteVenta();
        despachar(venta, linea(producto, 4, 77, ""));

        JsonNode t = enviar(get("/api/v1/lotes/{id}/trazabilidad", loteDe(contenedor)), null, 200);
        assertEquals("T" + producto, t.at("/lote/numeroLote").asText());
        assertEquals("MANUAL", t.at("/origen/0/tipoRecepcion").asText());
        assertDecimal(10, t.at("/origen/0/cantidad"));
        assertEquals(contenedor, t.at("/existencias/0/contenedorId").asLong());
        assertEquals("RECEPCION", t.at("/movimientos/contenido/0/tipo").asText());
        assertEquals("AJUSTE_VENTA", t.at("/movimientos/contenido/1/tipo").asText());
        assertEquals(venta, t.at("/ventas/0/ventaId").asLong());
        assertEquals(77, t.at("/ventas/0/referenciaLineaId").asLong());
        assertDecimal(4, t.at("/ventas/0/cantidad"));
        assertDecimal(10, t.at("/resumen/entradas"));
        assertDecimal(4, t.at("/resumen/salidas"));
        assertDecimal(6, t.at("/resumen/saldo"));
    }

    @Test
    void unLoteNoAdmiteDosVencimientos() throws Exception {
        long producto = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 1, "U" + producto, LocalDate.of(2031, 1, 1));
        cuerpoDe(post("/api/v1/recepciones").header("Idempotency-Key", java.util.UUID.randomUUID().toString()), """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL","lineas":[{"productoId":%d,"unidadId":%d,"ubicacionId":%d,
                "cantidad":1,"numeroLote":"U%d","fechaVencimiento":"2032-01-01"}]}"""
                .formatted(bodegaId, producto, unidadId, ubicacionId, producto), 400);
    }
}
