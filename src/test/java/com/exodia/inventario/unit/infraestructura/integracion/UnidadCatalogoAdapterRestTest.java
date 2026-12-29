package com.exodia.inventario.unit.infraestructura.integracion;

import com.exodia.inventario.domain.enums.Magnitud;
import com.exodia.inventario.infraestructura.integracion.UnidadCatalogoAdapterRest;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.Sesion;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.MetricasCliente;
import com.exodia.sesion.cliente.PropiedadesDestinos;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class UnidadCatalogoAdapterRestTest {

    private static final String TOKEN = "t".repeat(43);

    private HttpServer servidor;
    private volatile int estado = 200;
    private volatile String respuesta = """
            {"exito":true,"datos":{"id":5,"codigo":"LB","nombre":"Libra","abreviatura":"lb","magnitud":"MASA",
             "factorReferencia":0.45359237,"decimales":4,"activo":true,"version":3,"codigoMh":36}}
            """;
    private final List<String> peticiones = new CopyOnWriteArrayList<>();
    private UnidadCatalogoAdapterRest adapter;

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", intercambio -> {
            peticiones.add(intercambio.getRequestMethod() + " " + intercambio.getRequestURI() + " "
                    + intercambio.getRequestHeaders().getFirst("X-Empresa-Id"));
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        var entorno = new MockEnvironment().withProperty("CATALOGO_BASE_URL",
                "http://127.0.0.1:" + servidor.getAddress().getPort());
        entorno.setActiveProfiles("test");
        adapter = new UnidadCatalogoAdapterRest(new ClientesInternos(new PropiedadesDestinos(entorno), MetricasCliente.delEntorno(), TokensFalsos.crear()));
        var sesion = com.exodia.sesion.prueba.SesionesDePrueba.conModulos(3L, 1L, List.of("inventario"), Instant.now().plusSeconds(300), "E", "Empresa", false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(sesion, TOKEN, List.of()));
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
        SecurityContextHolder.clearContext();
    }

    @Test
    void traeLaUnidadConSuMagnitudYFactor() {
        var datos = adapter.buscar(1L, 5L).orElseThrow();

        assertEquals("GET /interno/v1/unidades/5 1", peticiones.getFirst());
        assertEquals(Magnitud.MASA, datos.medida().magnitud());
        assertEquals(new BigDecimal("0.45359237"), datos.medida().factorReferencia());
        assertEquals(4, datos.decimales());
        assertEquals(3, datos.version());
    }

    @Test
    void unaUnidadQueCatalogoNoTieneQuedaVacia() {
        estado = 404;
        respuesta = "{\"exito\":false}";

        assertTrue(adapter.buscar(1L, 5L).isEmpty());
    }

    @Test
    void unaCaidaOUnaRespuestaIncoherenteNoSeDanPorBuenas() {
        estado = 500;
        assertEquals(503, assertThrows(FalloRemoto.class, () -> adapter.buscar(1L, 5L)).estado());

        estado = 200;
        respuesta = respuesta.replace("\"MASA\"", "\"OTRA\"");
        assertEquals(503, assertThrows(FalloRemoto.class, () -> adapter.buscar(1L, 5L)).estado());

        respuesta = respuesta.replace("\"OTRA\"", "\"MASA\"");
        assertEquals(503, assertThrows(FalloRemoto.class, () -> adapter.buscar(1L, 6L)).estado());
    }
}
