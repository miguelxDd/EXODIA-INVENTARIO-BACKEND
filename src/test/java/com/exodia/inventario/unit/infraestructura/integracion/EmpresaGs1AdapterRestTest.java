package com.exodia.inventario.unit.infraestructura.integracion;

import com.exodia.inventario.infraestructura.integracion.EmpresaGs1Adapter;
import com.exodia.inventario.infraestructura.integracion.EmpresaGs1AdapterRest;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class EmpresaGs1AdapterRestTest {

    private HttpServer servidor;
    private volatile String cuerpo;
    private volatile String token;

    @BeforeEach
    void arrancar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/interno/v1/empresas/7", peticion -> {
            token = peticion.getRequestHeaders().getFirst("X-Empresas-Token");
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            peticion.getResponseHeaders().add("Content-Type", "application/json");
            peticion.sendResponseHeaders(200, bytes.length);
            peticion.getResponseBody().write(bytes);
            peticion.close();
        });
        servidor.start();
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    private EmpresaGs1Adapter adaptador(String credencial) {
        return new EmpresaGs1AdapterRest(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort()), credencial);
    }

    @Test
    void leeElPrefijoYTrataSuAusenciaComoSinPrefijo() {
        cuerpo = """
                {"id":7,"codigo":"E7","nombre":"Siete","activa":true,"prefijoGs1":"7501234","digitoExtensionSscc":3}""";
        assertEquals(new EmpresaGs1Adapter.Gs1("7501234", 3), adaptador("secreto").consultar(7).orElseThrow());
        assertEquals("secreto", token);

        cuerpo = """
                {"id":7,"codigo":"E7","nombre":"Siete","activa":true}""";
        assertEquals(new EmpresaGs1Adapter.Gs1(null, 0), adaptador("secreto").consultar(7).orElseThrow());
    }

    @Test
    void sinTokenNoLlama() {
        assertTrue(adaptador("").consultar(7).isEmpty());
    }
}
