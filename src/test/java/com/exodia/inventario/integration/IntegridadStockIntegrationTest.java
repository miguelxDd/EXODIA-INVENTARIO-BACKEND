package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@Tag("integration")
class IntegridadStockIntegrationTest extends EscenarioLotesIntegrationTest {

    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() throws Exception {
        prepararEscenario("IN");
        autenticarAdministrador(empresaId);
        enviar(patch("/api/v1/configuracion-empresa"), "{\"politicaSalida\":\"FEFO\",\"venderVencidos\":false}", 200);
    }

    private long picking(long producto, int cantidad, Long venta, int esperado) throws Exception {
        String referencia = venta == null ? "\"tipoPicking\":\"GENERAL\""
                : "\"tipoPicking\":\"ORDEN_VENTA\",\"tipoReferencia\":\"VENTA\",\"referenciaId\":" + venta;
        long orden = enviar(post("/api/v1/picking").header("Idempotency-Key", java.util.UUID.randomUUID().toString()),
                "{\"bodegaId\":%d,%s,\"lineas\":[{\"productoId\":%d,\"unidadId\":%d,\"cantidadSolicitada\":%d}]}"
                        .formatted(bodegaId, referencia, producto, unidadId, cantidad), 201).path("id").asLong();
        cuerpoDe(patch("/api/v1/picking/{id}/ejecutar", orden), "{}", esperado);
        return orden;
    }

    private long reservar(long contenedor, int cantidad, long venta) throws Exception {
        return enviar(post("/api/v1/reservas"),
                "{\"contenedorId\":%d,\"cantidadReservada\":%d,\"tipoReferencia\":\"VENTA\",\"referenciaId\":%d}"
                        .formatted(contenedor, cantidad, venta), 201).path("id").asLong();
    }

    private JsonNode ficha(long contenedor) throws Exception {
        return consultar("tipo", "CONTENEDOR", contenedor);
    }

    @Test
    void elPickingNoTomaLotesVencidosNiEnCuarentena() throws Exception {
        long producto = siguienteProducto();
        long cuarentena = recepcionarLote(producto, ubicacionId, 5, "Q" + producto, LocalDate.now().plusDays(5))
                .path("contenedorId").asLong();
        long vencido = recepcionarLote(producto, ubicacionId, 5, "V" + producto, LocalDate.now().minusDays(1))
                .path("contenedorId").asLong();
        long bueno = recepcionarLote(producto, ubicacionId, 5, "B" + producto, LocalDate.now().plusDays(60))
                .path("contenedorId").asLong();
        long lote = ficha(cuarentena).at("/contenedores/contenido/0/loteId").asLong();
        enviar(patch("/api/v1/lotes/{id}", lote), "{\"estado\":\"CUARENTENA\"}", 200);

        picking(producto, 6, null, 422);
        picking(producto, 4, null, 200);

        assertDecimal(5, ficha(cuarentena).at("/totales/saldo"));
        assertDecimal(5, ficha(vencido).at("/totales/saldo"));
        assertDecimal(1, ficha(bueno).at("/totales/saldo"));
    }

    @Test
    void laEmpresaPuedePermitirVenderVencidos() throws Exception {
        long producto = siguienteProducto();
        recepcionarLote(producto, ubicacionId, 5, "V" + producto, LocalDate.now().minusDays(1));

        picking(producto, 1, null, 422);
        enviar(patch("/api/v1/configuracion-empresa"), "{\"venderVencidos\":true}", 200);
        picking(producto, 1, null, 200);
        enviar(patch("/api/v1/configuracion-empresa"), "{\"venderVencidos\":false}", 200);
    }

    @Test
    void elPickingDeUnaVentaConsumePrimeroSusReservasYNoDejaNadaReservado() throws Exception {
        long producto = siguienteProducto();
        long primero = recepcionarLote(producto, ubicacionId, 5, "P" + producto, LocalDate.now().plusDays(20))
                .path("contenedorId").asLong();
        long reservado = recepcionarLote(producto, ubicacionId, 5, "R" + producto, LocalDate.now().plusDays(90))
                .path("contenedorId").asLong();
        long venta = siguienteVenta();
        long completa = reservar(reservado, 5, venta);

        picking(producto, 6, venta, 200);

        assertDecimal(0, ficha(reservado).at("/totales/saldo"));
        assertDecimal(4, ficha(primero).at("/totales/saldo"));
        assertEquals("CUMPLIDA", enviar(get("/api/v1/reservas/{id}", completa), null, 200).path("estado").asText());
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM inv_reservas WHERE referencia_id = ? "
                + "AND estado IN ('PENDIENTE','PARCIAL')", Long.class, venta));
    }

    @Test
    void agotadoSigueAlSaldoRealEnTodosLosCaminos() throws Exception {
        long producto = siguienteProducto();
        long contenedor = recepcionarLote(producto, ubicacionId, 3, null, null).path("contenedorId").asLong();
        picking(producto, 3, null, 200);
        assertEquals("AGOTADO", estado(contenedor));

        enviar(post("/api/v1/ajustes").header("Idempotency-Key", java.util.UUID.randomUUID().toString()),
                "{\"bodegaId\":%d,\"tipoAjusteCodigo\":\"CANTIDAD\",\"lineas\":[{\"contenedorId\":%d,\"cantidadNueva\":2}]}"
                        .formatted(bodegaId, contenedor), 201);
        assertEquals("DISPONIBLE", estado(contenedor));
        picking(producto, 2, null, 200);
        assertEquals("AGOTADO", estado(contenedor));
        assertCuadraElProducto(producto);
    }

    private java.util.List<Integer> aLaVez(java.util.List<org.springframework.test.web.servlet.RequestBuilder> peticiones) {
        var salida = new java.util.concurrent.CountDownLatch(1);
        var hilos = java.util.concurrent.Executors.newFixedThreadPool(peticiones.size());
        try {
            var intentos = peticiones.stream().map(p -> hilos.submit(() -> {
                salida.await();
                return mockMvc.perform(p).andReturn().getResponse().getStatus();
            })).toList();
            salida.countDown();
            var estados = new java.util.ArrayList<Integer>();
            for (var intento : intentos) estados.add(intento.get(30, java.util.concurrent.TimeUnit.SECONDS));
            return estados;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        } finally {
            hilos.shutdownNow();
        }
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder conCuerpo(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.header("Authorization", AUTORIZACION).contentType("application/json").content(cuerpo);
    }

    private String venta(String... lineas) {
        return "{\"bodegaId\":%d,\"ventaId\":%d,\"lineas\":[%s]}"
                .formatted(bodegaId, siguienteVenta(), String.join(",", lineas));
    }

    private String lineaVenta(long producto, int cantidad) {
        return "{\"productoId\":%d,\"unidadId\":%d,\"cantidad\":%d}".formatted(producto, unidadId, cantidad);
    }

    @Test
    void ventaPickingYTrasladoALaVezSobreElMismoSaldoSoloPasaUno() throws Exception {
        for (int ronda = 0; ronda < 3; ronda++) {
            long producto = siguienteProducto();
            long contenedor = recepcionarLote(producto, ubicacionId, 5, "C" + producto, null)
                    .path("contenedorId").asLong();
            long orden = enviar(post("/api/v1/picking").header("Idempotency-Key", java.util.UUID.randomUUID().toString()),
                    "{\"bodegaId\":%d,\"tipoPicking\":\"GENERAL\",\"lineas\":[{\"productoId\":%d,\"unidadId\":%d,\"cantidadSolicitada\":4}]}"
                            .formatted(bodegaId, producto, unidadId), 201).path("id").asLong();
            long destino = enviar(post("/api/v1/bodegas"),
                    "{\"codigo\":\"CC%d\",\"nombre\":\"Destino\"}".formatted(producto), 201).path("id").asLong();
            long traslado = enviar(post("/api/v1/transferencias"), """
                    {"bodegaOrigenId":%d,"bodegaDestinoId":%d,"tipoTransferencia":"POR_PRODUCTO",
                    "lineas":[{"productoId":%d,"unidadId":%d,"cantidadSolicitada":4}]}"""
                    .formatted(bodegaId, destino, producto, unidadId), 201).path("id").asLong();
            enviar(patch("/api/v1/transferencias/{id}/confirmar", traslado), null, 200);

            var estados = aLaVez(java.util.List.of(
                    conCuerpo(post("/api/v1/ventas-ajustes"), venta(lineaVenta(producto, 4))),
                    conCuerpo(post("/api/v1/ventas-ajustes"), venta(lineaVenta(producto, 4))),
                    conCuerpo(patch("/api/v1/picking/{id}/ejecutar", orden), "{}"),
                    conCuerpo(patch("/api/v1/transferencias/{id}/despachar", traslado), "{}")));

            assertEquals(1, estados.stream().filter(e -> e < 300).count(), estados.toString());
            assertEquals(3, estados.stream().filter(e -> e >= 400 && e < 500).count(), estados.toString());
            assertDecimal(1, ficha(contenedor).at("/totales/saldo"));
            assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM inv_operaciones WHERE contenedor_id = ? "
                    + "AND cantidad < 0", Long.class, contenedor));
            assertCuadraElProducto(producto);
        }
    }

    @Test
    void dosVentasConLasLineasCruzadasNoSeInterbloquean() throws Exception {
        for (int ronda = 0; ronda < 5; ronda++) {
            long a = siguienteProducto();
            long b = siguienteProducto();
            recepcionarLote(a, ubicacionId, 10, null, null);
            recepcionarLote(b, ubicacionId, 10, null, null);

            var estados = aLaVez(java.util.List.of(
                    conCuerpo(post("/api/v1/ventas-ajustes"), venta(lineaVenta(a, 2), lineaVenta(b, 2))),
                    conCuerpo(post("/api/v1/ventas-ajustes"), venta(lineaVenta(b, 2), lineaVenta(a, 2)))));

            assertEquals(java.util.List.of(201, 201), estados);
        }
    }

    @Test
    void laBaseImpideElSaldoNegativoAunSinElBloqueoDeLaAplicacion() throws Exception {
        long producto = siguienteProducto();
        long contenedor = recepcionarLote(producto, ubicacionId, 5, null, null).path("contenedorId").asLong();
        String salida = """
                INSERT INTO inv_operaciones (empresa_id, contenedor_id, codigo_barras, producto_id, bodega_id,
                ubicacion_id, unidad_id, tipo_operacion_id, cantidad)
                SELECT empresa_id, contenedor_id, codigo_barras, producto_id, bodega_id, ubicacion_id, unidad_id,
                (SELECT id FROM inv_tipos_operacion WHERE codigo = 'PICKING'), -4 FROM inv_operaciones WHERE contenedor_id = ? AND cantidad > 0""";
        var fuente = jdbc.getDataSource();
        try (var una = fuente.getConnection(); var otra = fuente.getConnection()) {
            una.setAutoCommit(false);
            otra.setAutoCommit(false);
            for (var conexion : java.util.List.of(una, otra)) {
                try (var insercion = conexion.prepareStatement(salida)) {
                    insercion.setLong(1, contenedor);
                    insercion.executeUpdate();
                }
            }
            var hilos = java.util.concurrent.Executors.newFixedThreadPool(2);
            try {
                var confirmaciones = java.util.List.of(una, otra).stream().map(c -> hilos.submit(() -> {
                    c.commit();
                    return true;
                })).toList();
                int confirmadas = 0;
                for (var confirmacion : confirmaciones) {
                    try {
                        confirmacion.get(30, java.util.concurrent.TimeUnit.SECONDS);
                        confirmadas++;
                    } catch (java.util.concurrent.ExecutionException rechazada) {
                        // saldo insuficiente o interbloqueo: en ambos casos no queda negativo
                    }
                }
                assertEquals(1, confirmadas);
            } finally {
                hilos.shutdownNow();
                una.rollback();
                otra.rollback();
            }
        }
        assertDecimal(1, ficha(contenedor).at("/totales/saldo"));
    }

    private void assertCuadraElProducto(long producto) throws Exception {
        JsonNode conciliacion = enviar(get("/api/v1/conciliacion"), null, 200);
        assertEquals(true, conciliacion.path("cuadra").asBoolean(), conciliacion.path("diferencias").toString());
    }

    private String estado(long contenedor) {
        return jdbc.queryForObject("SELECT e.codigo FROM inv_contenedores c JOIN inv_estados_contenedor e "
                + "ON e.id = c.estado_id WHERE c.id = ?", String.class, contenedor);
    }

    @Test
    void laBaseProtegeElKardexYElLoteEsUnico() throws Exception {
        long producto = siguienteProducto();
        long contenedor = recepcionarLote(producto, ubicacionId, 3, "U" + producto, null).path("contenedorId").asLong();

        assertThrows(DataAccessException.class,
                () -> jdbc.update("UPDATE inv_operaciones SET cantidad = 99 WHERE contenedor_id = ?", contenedor));
        assertThrows(DataAccessException.class,
                () -> jdbc.update("DELETE FROM inv_operaciones WHERE contenedor_id = ?", contenedor));
        assertThrows(DataAccessException.class, () -> jdbc.update("""
                INSERT INTO inv_operaciones (empresa_id, contenedor_id, codigo_barras, producto_id, bodega_id,
                ubicacion_id, unidad_id, tipo_operacion_id, cantidad)
                SELECT empresa_id, contenedor_id, codigo_barras, producto_id, bodega_id, ubicacion_id, unidad_id,
                tipo_operacion_id, -100 FROM inv_operaciones WHERE contenedor_id = ? LIMIT 1""", contenedor));
        assertThrows(DataAccessException.class, () -> jdbc.update("INSERT INTO inv_lotes (empresa_id, numero_lote, "
                + "producto_id) VALUES (?, ?, ?)", empresaId, "U" + producto, producto));
    }
}
