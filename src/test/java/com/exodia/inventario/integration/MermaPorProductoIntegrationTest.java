package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("integration")
class MermaPorProductoIntegrationTest extends EscenarioCoberturaBase {

    private static final String RUTA = "/api/v1/mermas/por-producto";

    @Override
    protected long empresaDelEscenario() {
        return 7106L;
    }

    private String merma(long producto, int cantidad, boolean simular) {
        return """
                {"productoId": %d, "bodegaId": %d, "unidadId": %d, "cantidad": %d, "simular": %s}
                """.formatted(producto, bodega, unidad, cantidad, simular);
    }

    @Test
    void simulaYLuegoRepartePorOrdenDeSalidaSinRepetirElDescuento() throws Exception {
        long producto = nuevoProducto();
        long primero = recibir(producto, unidad, ubicacion, 4);
        long segundo = recibir(producto, unidad, ubicacion, 6);

        JsonNode simulada = datos(llamar(post(RUTA), merma(producto, 5, true), null), 200);
        assertEquals(primero, simulada.at("/asignaciones/0/contenedorId").asLong());
        assertEquals(1.0, simulada.at("/asignaciones/1/cantidad").asDouble(), 0.0001);
        assertStock(primero, 4);
        datos(llamar(post(RUTA), merma(producto, 5, false), null), 400);

        String clave = UUID.randomUUID().toString();
        datos(llamar(post(RUTA), merma(producto, 5, false), clave), 201);
        datos(llamar(post(RUTA), merma(producto, 5, false), clave), 201);
        datos(llamar(post(RUTA), merma(producto, 2, false), clave), 409);

        assertStock(primero, 0);
        assertStock(segundo, 5);
        enviar(post(RUTA), merma(producto, 6, false), 422);
        assertStock(segundo, 5);
    }

    @Test
    void dosMermasSimultaneasNoDejanStockNegativo() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 8);
        Callable<MvcResult> accion = () -> llamar(post(RUTA), merma(producto, 5, false), UUID.randomUUID().toString());

        try (var hilos = Executors.newFixedThreadPool(2)) {
            var estados = hilos.invokeAll(List.of(accion, accion)).stream().map(f -> {
                try {
                    return f.get().getResponse().getStatus();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).sorted().toList();
            assertEquals(List.of(201, 422), estados);
        }
        assertStock(contenedor, 3);
    }

    @Test
    void otraEmpresaNoMermaLaBodegaAjena() throws Exception {
        long producto = nuevoProducto();
        recibir(producto, unidad, ubicacion, 4);
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (7107, 'COB-7107', 'Ajena') "
                + "ON CONFLICT DO NOTHING");
        autenticarEmpresa(7107L);
        empresa = 7107L;

        enviar(post(RUTA), merma(producto, 1, false), 404);
    }
}
