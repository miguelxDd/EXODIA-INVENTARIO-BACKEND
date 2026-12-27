package com.exodia.inventario.unit.infraestructura.integracion;

import com.exodia.inventario.domain.enums.EstadoSucursal;
import com.exodia.inventario.infraestructura.integracion.CanalEstructuraRest;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.cliente.MetricasCliente;
import com.exodia.sesion.cliente.PropiedadesDestinos;
import com.exodia.sesion.servicio.TokensServicio;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("unit")
class CanalEstructuraRestTest {

    private HttpServer servidor;
    private CanalEstructuraRest canal;

    @BeforeEach
    void levantar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        responder("/interno/v1/sucursales", 200, """
                {"exito":true,"datos":[{"id":1,"codigo":"001","nombre":"Casa matriz","esCasaMatriz":true,
                 "activa":true,"estado":"ACTIVA","codEstable":"M001","version":0,"puntosVenta":[]}]}""");
        responder("/interno/v1/sucursales/7", 404, "{\"codigo\":\"CFG-010\",\"mensaje\":\"No existe\"}");
        responder("/interno/v1/sucursales/8", 404, "{\"mensaje\":\"Ruta desconocida\"}");
        servidor.start();
        var entorno = new MockEnvironment().withProperty("exodia.destinos.configuracion.url",
                "http://127.0.0.1:" + servidor.getAddress().getPort());
        entorno.setActiveProfiles("test");
        TokensServicio tokens = mock(TokensServicio.class);
        when(tokens.obtener(any())).thenReturn("token-de-servicio");
        canal = new CanalEstructuraRest(new ClientesInternos(new PropiedadesDestinos(entorno),
                MetricasCliente.delEntorno(), tokens));
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    @Test
    void leeLaEstructuraCompleta() {
        var sucursal = canal.sucursales(1).getFirst();

        assertEquals("Casa matriz", sucursal.nombre());
        assertTrue(sucursal.esCasaMatriz());
        assertEquals(EstadoSucursal.ACTIVA, sucursal.estado());
    }

    @Test
    void soloElNoEncontradoDeConfiguracionSignificaQueNoExiste() {
        assertTrue(canal.sucursal(1, 7).isEmpty());
        assertThrows(FalloRemoto.class, () -> canal.sucursal(1, 8));
    }

    private void responder(String ruta, int estado, String cuerpo) {
        servidor.createContext(ruta, intercambio -> {
            byte[] bytes = intercambio.getRequestURI().getPath().equals(ruta)
                    ? cuerpo.getBytes(StandardCharsets.UTF_8) : new byte[0];
            intercambio.getResponseHeaders().set("Content-Type", "application/json");
            intercambio.sendResponseHeaders(bytes.length == 0 ? 500 : estado, bytes.length == 0 ? -1 : bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
    }
}
