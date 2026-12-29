package com.exodia.inventario.unit.infraestructura.integracion;

import com.exodia.inventario.infraestructura.integracion.TerceroAdapterRest;
import com.exodia.inventario.infraestructura.integracion.UnidadCatalogoAdapterRest;
import com.exodia.sesion.Sesion;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.MetricasCliente;
import com.exodia.sesion.cliente.PropiedadesDestinos;
import com.exodia.sesion.servicio.ClienteAccesosServicio;
import com.exodia.sesion.servicio.TokensServicio;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class AdaptadoresEnLlamadaDeServicioTest {

    @Test
    void consultanCatalogoConSuIdentidadCuandoNoHaySesionDeUsuario() throws IOException {
        var peticiones = new CopyOnWriteArrayList<String>();
        var solicitudes = new CopyOnWriteArrayList<String>();
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", intercambio -> {
            boolean token = intercambio.getRequestURI().getPath().equals("/interno/v1/tokens");
            String cuerpo = new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (token) solicitudes.add(cuerpo);
            else peticiones.add(intercambio.getRequestURI().getPath() + " "
                    + intercambio.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = (token ? "{\"exito\":true,\"datos\":{\"token\":\"de-servicio\",\"expiraEn\":\""
                    + Instant.now().plusSeconds(120) + "\"}}" : "{\"exito\":false}").getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(token ? 200 : 404, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        try {
            String url = "http://127.0.0.1:" + servidor.getAddress().getPort();
            var entorno = new MockEnvironment().withProperty("CATALOGO_BASE_URL", url).withProperty("ACCESOS_URL", url);
            entorno.setActiveProfiles("test");
            var destinos = new PropiedadesDestinos(entorno);
            var clientes = new ClientesInternos(destinos, MetricasCliente.delEntorno(), new TokensServicio(
                    "inventario", "s".repeat(43), new ClienteAccesosServicio(() -> destinos.destino("accesos"))));
            var delegada = com.exodia.sesion.prueba.SesionesDePrueba.conModulos(3L, 1L, List.of(), Instant.now().plusSeconds(300), null, null, false, Set.of(),
                    null, null, new Sesion.Origen(Sesion.Origen.Tipo.DELEGADA, "ventas"), null);
            SecurityContextHolder.getContext().setAuthentication(
                    new PreAuthenticatedAuthenticationToken(delegada, "token-de-ventas", List.of()));

            assertTrue(new UnidadCatalogoAdapterRest(clientes).buscar(1L, 5L).isEmpty());
            assertTrue(new TerceroAdapterRest(clientes).describir(1L, 6L).isEmpty());

            assertEquals(List.of("/interno/v1/unidades/5 Bearer de-servicio",
                    "/interno/v1/terceros/6 Bearer de-servicio"), peticiones);
            assertTrue(solicitudes.getFirst().contains("catalogo.unidad.consultar"));
            solicitudes.forEach(s -> assertFalse(s.contains("token-de-ventas")));
        } finally {
            servidor.stop(0);
            SecurityContextHolder.clearContext();
        }
    }
}
