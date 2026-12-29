package com.exodia.inventario.unit.infraestructura.integracion;

import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.RecepcionRechazadaException;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter.LineaRecepcionCompra;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapterRest;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.Sesion;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.MetricasCliente;
import com.exodia.sesion.cliente.PropiedadesDestinos;
import com.exodia.sesion.correlacion.Correlacion;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class ComprasAdapterRestTest {
    private static final String TOKEN = "t".repeat(43);
    private static final String ORDEN = """
            {"exito":true,"datos":{"id":5,"proveedorId":9,"estado":"APROBADA","total":25,
             "lineas":[{"id":1,"productoId":11,"cantidad":10,"precioUnitario":2.5,"cantidadRecibida":0,"saldo":10}]}}
            """;

    private HttpServer servidor;
    private final AtomicInteger estado = new AtomicInteger(200);
    private final List<String> peticiones = new CopyOnWriteArrayList<>();
    private volatile String respuesta = ORDEN;
    private volatile String correlacion;
    private ComprasAdapterRest adapter;

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::atender);
        servidor.start();
        var entorno = new MockEnvironment().withProperty("COMPRAS_BASE_URL",
                "http://127.0.0.1:" + servidor.getAddress().getPort());
        entorno.setActiveProfiles("test");
        adapter = new ComprasAdapterRest(new ClientesInternos(new PropiedadesDestinos(entorno), MetricasCliente.delEntorno(), TokensFalsos.crear()));
        var sesion = com.exodia.sesion.prueba.SesionesDePrueba.conModulos(3L, 1L, List.of("inventario"), Instant.now().plusSeconds(300), "E", "Empresa", false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(sesion, TOKEN, List.of()));
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
        SecurityContextHolder.clearContext();
    }

    private void atender(HttpExchange intercambio) throws IOException {
        String cuerpo = new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        peticiones.add(intercambio.getRequestMethod() + " " + intercambio.getRequestURI() + " "
                + intercambio.getRequestHeaders().getFirst("Authorization") + " "
                + intercambio.getRequestHeaders().getFirst("X-Empresa-Id") + " "
                + intercambio.getRequestHeaders().getFirst("Idempotency-Key") + " " + cuerpo);
        byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
        correlacion = intercambio.getRequestHeaders().getFirst("X-Correlation-Id");
        intercambio.getResponseHeaders().add("Content-Type", "application/json");
        intercambio.sendResponseHeaders(estado.get(), bytes.length);
        intercambio.getResponseBody().write(bytes);
        intercambio.close();
    }

    private void recibir(String clave) {
        adapter.registrarRecepcion(1L, 5L, clave, 9L, 3L, List.of(new LineaRecepcionCompra(11L, new BigDecimal("4"))));
    }

    @Test
    void consultaLaOrdenConIdentidadDeServicio() {
        var orden = adapter.consultarOrden(1L, 5L);
        assertEquals(9L, orden.proveedorId());
        assertTrue(orden.admiteRecepciones());
        assertEquals(new BigDecimal("10"), orden.lineas().get(0).saldoBase());
        assertEquals("GET /interno/v1/ordenes-compra/5 Bearer svc:compras.orden.consultar 1 null ", peticiones.get(0));
    }

    @Test
    void propagaLaCorrelacionACompras() {
        try (var abierta = Correlacion.abrir("web-0001-inv")) {
            adapter.consultarOrden(1L, 5L);
        }
        assertEquals("web-0001-inv", correlacion);
    }

    @Test
    void tomaSaldoYPrecioEnUnidadBase() {
        respuesta = """
                {"exito":true,"datos":{"id":5,"proveedorId":9,"estado":"PARCIAL",
                 "lineas":[{"productoId":11,"presentacionId":100,"unidadBaseId":1,"factor":24,"cantidad":2,
                   "cantidadBase":48,"precioUnitario":24,"precioBase":1,"saldo":0.75,"saldoBase":18}]}}
                """;
        var linea = adapter.consultarOrden(1L, 5L).lineas().get(0);
        assertEquals(new BigDecimal("18"), linea.saldoBase());
        assertEquals(new BigDecimal("1"), linea.precioBase());
        assertEquals(1L, linea.unidadBaseId());
    }

    @Test
    void unaOrdenSinDatosDeUnidadUsaSaldoYPrecioDeSiempre() {
        var linea = adapter.consultarOrden(1L, 5L).lineas().get(0);
        assertEquals(new BigDecimal("2.5"), linea.precioBase());
        assertEquals(null, linea.unidadBaseId());
    }

    @Test
    void registraLaRecepcionConClaveDerivadaYReferenciaDeInventario() {
        respuesta = "{\"exito\":true,\"datos\":{\"id\":77,\"lineas\":[{\"productoId\":11,\"costoImporte\":10.00}]}}";
        estado.set(201);
        recibir("cmd-0001");
        recibir("cmd-0001");
        assertEquals(2, peticiones.size());
        assertEquals(peticiones.get(0), peticiones.get(1));
        assertTrue(peticiones.get(0).startsWith(
                "POST /interno/v1/ordenes-compra/5/recepciones Bearer svc:compras.recepcion.registrar 1 inv-rec:cmd-0001 "));
        assertTrue(peticiones.get(0).contains("\"referenciaExterna\":\"inv:cmd-0001\""));
        assertTrue(peticiones.get(0).contains("\"bodegaId\":3"));
        assertTrue(peticiones.get(0).contains("\"proveedorId\":9"));
        assertTrue(peticiones.get(0).contains("\"productoId\":11"));
    }

    @Test
    void devuelveElImporteQueFijaComprasYNoAdmiteQueFalte() {
        respuesta = "{\"exito\":true,\"datos\":{\"id\":77,\"lineas\":[{\"productoId\":11,\"costoImporte\":30.00}]}}";
        estado.set(201);
        assertEquals(new BigDecimal("30.00"), adapter.registrarRecepcion(1L, 5L, "cmd-0001", 9L, 3L,
                List.of(new LineaRecepcionCompra(11L, new BigDecimal("72")))).get(11L));
        respuesta = "{\"exito\":true,\"datos\":{\"id\":77,\"lineas\":[{\"productoId\":11}]}}";
        assertEquals(503, assertThrows(FalloRemoto.class, () -> recibir("cmd-0002")).estado());
    }

    @Test
    void usaUnHashCuandoLaClaveNoCabeEnElContratoDeCompras() {
        respuesta = "{\"exito\":true,\"datos\":{\"id\":77,\"lineas\":[{\"productoId\":11,\"costoImporte\":10.00}]}}";
        estado.set(201);
        recibir("x".repeat(128));
        recibir("clave con espacios");
        for (String peticion : peticiones) {
            String clave = peticion.split(" ")[5];
            assertTrue(clave.matches("inv-rec:[0-9a-f]{64}"), clave);
        }
    }

    @Test
    void traduceLosErroresDeCompras() {
        estado.set(404);
        assertThrows(EntidadNoEncontradaException.class, () -> adapter.consultarOrden(1L, 5L));
        assertThrows(EntidadNoEncontradaException.class, () -> recibir("cmd-0001"));
        estado.set(409);
        respuesta = "{\"exito\":false,\"mensaje\":\"La cantidad supera el saldo del producto 11\"}";
        var rechazo = assertThrows(RecepcionRechazadaException.class, () -> recibir("cmd-0001"));
        assertTrue(rechazo.getMessage().contains("supera el saldo del producto 11"));
        estado.set(403);
        assertEquals(403, assertThrows(FalloRemoto.class, () -> recibir("cmd-0001")).estado());
    }

    @Test
    void deniegaCuandoComprasNoRespondeOContestaDeFormaIncompleta() {
        estado.set(503);
        assertEquals(503, assertThrows(FalloRemoto.class, () -> recibir("cmd-0001")).estado());
        estado.set(201);
        respuesta = "{\"exito\":true,\"datos\":null}";
        assertEquals(503, assertThrows(FalloRemoto.class, () -> recibir("cmd-0002")).estado());
        estado.set(200);
        respuesta = "{\"exito\":true,\"datos\":{\"id\":5}}";
        assertEquals(503, assertThrows(FalloRemoto.class, () -> adapter.consultarOrden(1L, 5L)).estado());
        servidor.stop(0);
        assertEquals(503, assertThrows(FalloRemoto.class, () -> adapter.consultarOrden(1L, 5L)).estado());
    }

    @Test
    void nuncaEnviaElTokenDelUsuario() {
        adapter.consultarOrden(1L, 5L);
        assertTrue(peticiones.stream().noneMatch(p -> p.contains(TOKEN)));
    }
}
