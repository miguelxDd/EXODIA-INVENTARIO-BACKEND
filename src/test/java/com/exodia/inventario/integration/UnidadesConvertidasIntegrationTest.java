package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("integration")
class UnidadesConvertidasIntegrationTest extends EscenarioCoberturaBase {

    @org.junit.jupiter.api.BeforeEach
    void comoAdministrador() {
        autenticarAdministrador(empresa);
    }

    private long caja;

    @Override
    protected long empresaDelEscenario() {
        return 7101L;
    }

    @BeforeEach
    void unidades() throws Exception {
        caja = crearUnidad("CJ");
        enviar(post("/api/v1/conversiones-unidad"), """
                {"unidadOrigenId": %d, "unidadDestinoId": %d, "factorConversion": 12, "tipoOperacion": "MULTIPLICAR"}
                """.formatted(caja, unidad), 201);
        unidadBaseDelCatalogo(unidad);
    }

    private void convertirCajas(long contenedor, int cantidad) throws Exception {
        enviar(post("/api/v1/inventario/conversiones"), """
                {"contenedorId": %d, "unidadDestinoId": %d, "cantidadOrigen": %d}
                """.formatted(contenedor, unidad, cantidad), 200, 201);
    }

    @Test
    void despachaSoloDeLaUnidadPedidaYElSaldoNoMezclaUnidades() throws Exception {
        long producto = nuevoProducto();
        long enCajas = recibir(producto, caja, ubicacion, 5);
        long aConvertir = recibir(producto, caja, ubicacion, 2);
        convertirCajas(aConvertir, 2);

        JsonNode ajuste = enviar(post("/api/v1/ventas-ajustes"), venta(producto, unidad, 10), 201);

        assertEquals(1, ajuste.at("/asignaciones").size());
        assertEquals(aConvertir, ajuste.at("/asignaciones/0/contenedorId").asLong());
        assertStock(enCajas, 5);
        assertStock(aConvertir, 14);
        assertEquals(74.0, obtener("/api/v1/inventario/stock/producto-bodega?productoId=" + producto
                + "&bodegaId=" + bodega).asDouble(), 0.0001);
        assertEquals(5.0 + 14.0 / 12, obtener("/api/v1/inventario/stock/producto-bodega?productoId=" + producto
                + "&bodegaId=" + bodega + "&unidadId=" + caja).asDouble(), 0.0001);
    }

    @Test
    void elPickingTampocoTomaCajasCuandoPideUnidades() throws Exception {
        long producto = nuevoProducto();
        long enCajas = recibir(producto, caja, ubicacion, 5);
        long sueltas = recibir(producto, unidad, ubicacion, 3);
        long orden = crearPicking(producto, unidad, 3, null).get("id").asLong();

        enviar(patch("/api/v1/picking/" + orden + "/ejecutar"), null, 200);

        assertStock(enCajas, 5);
        assertStock(sueltas, 0);
    }

    @Test
    void laSalidaDeUnaVentaConservaSuUnidadAunqueElContenedorSeConviertaDespues() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 24);
        String cuerpo = venta(producto, unidad, 12);
        long ventaId = json.readTree(cuerpo).get("ventaId").asLong();
        enviar(post("/api/v1/ventas-ajustes"), cuerpo, 201);
        enviar(post("/api/v1/conversiones-unidad"), """
                {"unidadOrigenId": %d, "unidadDestinoId": %d, "factorConversion": 12, "tipoOperacion": "DIVIDIR"}
                """.formatted(unidad, caja), 201);
        enviar(post("/api/v1/inventario/conversiones"), """
                {"contenedorId": %d, "unidadDestinoId": %d, "cantidadOrigen": 12}
                """.formatted(contenedor, caja), 200, 201);

        JsonNode salida = obtener("/api/v1/ventas-ajustes/salidas/" + ventaId);

        assertEquals(unidad, salida.at("/lineas/0/unidadId").asLong());
        assertEquals(12.0, salida.at("/lineas/0/cantidad").asDouble(), 0.0001);
    }
}
