package com.exodia.inventario.unit;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.integracion.EventoOutbox;
import com.exodia.inventario.infraestructura.integracion.OutboxRelayHttp;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;

class OutboxRelayHttpTest {
    @Test
    void requiereAcuseExactoYRepiteElMismoIdentificador() throws Exception {
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var entregas = java.util.concurrent.ConcurrentHashMap.<String>newKeySet();
        var intentos = new AtomicInteger();
        servidor.createContext("/evento", peticion -> {
            peticion.getRequestBody().readAllBytes();
            var clave = peticion.getRequestHeaders().getFirst("Idempotency-Key");
            entregas.add(clave);
            int n = intentos.incrementAndGet();
            if (n > 1) peticion.getResponseHeaders().set("X-Evento-Confirmado", n == 2 ? "otro" : clave);
            peticion.sendResponseHeaders(204, -1);
            peticion.close();
        });
        servidor.start();
        try {
            var destino = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/evento");
            var entorno = new MockEnvironment();
            entorno.setActiveProfiles("test");
            var relay = new OutboxRelayHttp(destino, "t".repeat(43), new ObjectMapper(), entorno);
            var empresa = new Empresa();
            empresa.setId(7L);
            var evento = EventoOutbox.builder().empresa(empresa).aggregateId(5L)
                    .aggregateType("Recepcion").eventType("recibido").payloadJson("{}").build();
            evento.setId(3L);
            assertThrows(IllegalStateException.class, () -> relay.publicar(evento));
            assertThrows(IllegalStateException.class, () -> relay.publicar(evento));
            assertEquals("inventario:7:3", relay.publicar(evento));
            assertEquals(java.util.Set.of("inventario:7:3"), entregas);
            entorno.setActiveProfiles("prod");
            assertThrows(IllegalArgumentException.class,
                    () -> new OutboxRelayHttp(destino, "t".repeat(43), new ObjectMapper(), entorno));
        } finally {
            servidor.stop(0);
        }
    }
}
