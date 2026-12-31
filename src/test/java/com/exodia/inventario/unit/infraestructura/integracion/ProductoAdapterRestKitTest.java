package com.exodia.inventario.unit.infraestructura.integracion;

import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapterRest;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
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
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

@Tag("unit")
class ProductoAdapterRestKitTest {

    private HttpServer catalogo;
    private ProductoAdapterRest adapter;
    private String respuesta = """
                    {"exito": true, "datos": [{"id": 7, "sku": "COMBO", "nombre": "Combo", "unidadBaseId": 1,
                     "manejaLote": false, "manejaVencimiento": false, "tipo": "KIT"}]}
                    """;

    @BeforeEach
    void levantar() throws IOException {
        catalogo = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        catalogo.createContext("/interno/v1/validaciones/productos", peticion -> {
            byte[] cuerpo = respuesta.getBytes(StandardCharsets.UTF_8);
            peticion.getResponseHeaders().add("Content-Type", "application/json");
            peticion.sendResponseHeaders(200, cuerpo.length);
            peticion.getResponseBody().write(cuerpo);
            peticion.close();
        });
        catalogo.start();
        var entorno = new MockEnvironment()
                .withProperty("CATALOGO_BASE_URL", "http://127.0.0.1:" + catalogo.getAddress().getPort());
        entorno.setActiveProfiles("test");
        adapter = new ProductoAdapterRest(new ClientesInternos(new PropiedadesDestinos(entorno), MetricasCliente.delEntorno(), TokensFalsos.crear()), mock(UnidadRepository.class),
                mock(com.exodia.inventario.infraestructura.integracion.FichasProducto.class));
        var sesion = com.exodia.sesion.prueba.SesionesDePrueba.conModulos(1L, 3L, List.of("ventas"), Instant.now().plusSeconds(60), null, null, false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(sesion, "t".repeat(43), List.of()));
    }

    @AfterEach
    void apagar() {
        SecurityContextHolder.clearContext();
        catalogo.stop(0);
    }

    @Test
    void unKitNoSaleComoLineaPeroSiSePuedeConsultar() {
        var error = assertThrows(OperacionInvalidaException.class, () -> adapter.verificar(3L,
                List.of(ProductoAdapter.Referencia.deSalida(7L, 1L)), Set.of()));
        assertTrue(error.getMessage().contains("COMBO") && error.getMessage().contains("componentes"),
                error.getMessage());
        assertDoesNotThrow(() -> adapter.verificar(3L, List.of(new ProductoAdapter.Referencia(7L, 1L)), Set.of()));
    }

    @Test
    void elErrorNombraElProductoPorSuSkuYNuncaPorSuId() {
        respuesta = respuesta.replace("\"manejaLote\": false", "\"manejaLote\": true").replace("KIT", "SIMPLE");
        var error = assertThrows(OperacionInvalidaException.class, () -> adapter.verificar(3L,
                List.of(new ProductoAdapter.Referencia(7L, 1L, true, false, false)), Set.of()));
        assertEquals("El producto COMBO · Combo requiere lote", error.getMessage());
    }
}
