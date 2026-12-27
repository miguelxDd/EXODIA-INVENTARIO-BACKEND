package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Convertir un contenedor después no reescribe lo que ya dicen los documentos. */
@Tag("integration")
class InstantaneaUnidadIntegrationTest extends EscenarioCoberturaBase {

    private long docena;

    @Override
    protected long empresaDelEscenario() {
        return 7203L;
    }

    @BeforeEach
    void unidades() throws Exception {
        docena = crearUnidad("DZ");
        enviar(post("/api/v1/conversiones-unidad"), """
                {"unidadOrigenId": %d, "unidadDestinoId": %d, "factorConversion": 12, "tipoOperacion": "MULTIPLICAR"}
                """.formatted(docena, unidad), 201);
        unidadBaseDelCatalogo(unidad);
    }

    private void convertir(long contenedor, int cantidad) throws Exception {
        enviar(post("/api/v1/inventario/conversiones"), """
                {"contenedorId": %d, "unidadDestinoId": %d, "cantidadOrigen": %d}
                """.formatted(contenedor, docena, cantidad), 200, 201);
    }

    @Test
    void laSalidaPorPickingNoCambiaAlConvertirElContenedor() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 36);
        long venta = nuevoProducto();
        long orden = enviar(post("/api/v1/picking"), """
                {"bodegaId": %d, "tipoPicking": "ORDEN_VENTA", "tipoReferencia": "VENTA", "referenciaId": %d,
                 "lineas": [{"productoId": %d, "unidadId": %d, "cantidadSolicitada": 12}]}
                """.formatted(bodega, venta, producto, unidad), 201).get("id").asLong();
        enviar(patch("/api/v1/picking/" + orden + "/ejecutar"), null, 200);
        JsonNode antes = obtener("/api/v1/ventas-ajustes/salidas/" + venta);

        convertir(contenedor, 24);

        JsonNode despues = obtener("/api/v1/ventas-ajustes/salidas/" + venta);
        assertEquals(antes, despues);
        assertEquals(unidad, despues.at("/lineas/0/unidadId").asLong());
        assertEquals(12.0, despues.at("/lineas/0/cantidad").asDouble(), 0.0001);
    }

    @Test
    void conteoAjusteYMermaGuardanSuUnidad() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 36);
        long merma = enviar(post("/api/v1/mermas"), """
                {"contenedorId": %d, "cantidadMerma": 0.5, "motivoCodigo": null}
                """.formatted(contenedor), 200, 201).get("id").asLong();
        long conteo = enviar(post("/api/v1/conteos"), "{\"bodegaId\": %d}".formatted(bodega), 200, 201)
                .get("id").asLong();
        enviar(post("/api/v1/conteos/" + conteo + "/lineas"),
                "{\"contenedorId\": %d, \"cantidadContada\": 24}".formatted(contenedor), 200, 201);

        convertir(contenedor, 12);

        assertEquals(unidad, jdbc.queryForObject("SELECT unidad_id FROM inv_registros_merma WHERE id = ?",
                Long.class, merma));
        assertEquals(unidad, obtener("/api/v1/conteos/" + conteo).at("/lineas/0/unidadId").asLong());
    }

    @Test
    void noSeAplicaUnConteoHechoEnLaUnidadAnterior() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 24);
        long conteo = enviar(post("/api/v1/conteos"), "{\"bodegaId\": %d}".formatted(bodega), 200, 201)
                .get("id").asLong();
        enviar(post("/api/v1/conteos/" + conteo + "/lineas"),
                "{\"contenedorId\": %d, \"cantidadContada\": 20}".formatted(contenedor), 200, 201);
        convertir(contenedor, 24);

        enviar(patch("/api/v1/conteos/" + conteo + "/aplicar"), null, 400);

        assertStock(contenedor, 2);
    }
}
