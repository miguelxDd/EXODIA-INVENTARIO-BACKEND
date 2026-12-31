package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class VentasConsumoIntegrationTest extends EscenarioCoberturaBase {

    @org.junit.jupiter.api.BeforeEach
    void comoAdministrador() {
        autenticarAdministrador(empresa);
    }

    @Override
    protected long empresaDelEscenario() {
        return 7109L;
    }

    private String disponibles(long producto) {
        return "/api/v1/inventario/stock/disponible-fefo?productoId=" + producto + "&bodegaId=" + bodega;
    }

    @Test
    void disponibleFefoNoCuentaLoQueLaSalidaNoPodriaUsar() throws Exception {
        long producto = nuevoProducto();
        long bueno = recibir(producto, unidad, ubicacion, 2);
        long vencido = recibir(producto, unidad, ubicacion, 3);
        long cuarentena = recibir(producto, unidad, ubicacion, 4);
        long loteBloqueado = recibir(producto, unidad, ubicacion, 5);
        jdbc.update("UPDATE inv_contenedores SET fecha_vencimiento = CURRENT_DATE - 1 WHERE id = ?", vencido);
        jdbc.update("UPDATE inv_contenedores SET estado_id = (SELECT id FROM inv_estados_contenedor "
                + "WHERE codigo = 'CUARENTENA') WHERE id = ?", cuarentena);
        long lote = jdbc.queryForObject("INSERT INTO inv_lotes (empresa_id, numero_lote, producto_id, estado) "
                + "VALUES (?, ?, ?, 'BLOQUEADO') RETURNING id", Long.class, empresa, "L-" + sufijo(), producto);
        jdbc.update("UPDATE inv_contenedores SET lote_id = ? WHERE id = ?", lote, loteBloqueado);

        JsonNode lista = obtener(disponibles(producto));

        assertEquals(1, lista.size(), lista.toString());
        assertEquals(bueno, lista.at("/0/contenedorId").asLong());
        JsonNode error = enviar(post("/api/v1/ventas-ajustes"), venta(producto, unidad, 3), 422);
        assertTrue(error.get("mensaje").asText().startsWith("Stock insuficiente del producto sin datos de Catálogo en "),
                error.toString());
    }

    @Test
    void disponiblePorProductoSumaLoVendibleSinReservasDeVariosProductos() throws Exception {
        long conStock = nuevoProducto();
        long vencidoSolo = nuevoProducto();
        long reservado = recibir(conStock, unidad, ubicacion, 5);
        recibir(conStock, unidad, ubicacion, 2);
        long vencido = recibir(vencidoSolo, unidad, ubicacion, 3);
        jdbc.update("UPDATE inv_contenedores SET fecha_vencimiento = CURRENT_DATE - 1 WHERE id = ?", vencido);
        enviar(post("/api/v1/reservas"), """
                {"contenedorId":%d,"cantidadReservada":4,"tipoReferencia":"VENTA","referenciaId":1}
                """.formatted(reservado), 201);

        JsonNode lista = obtener("/api/v1/inventario/stock/disponible-por-producto?bodegaId=" + bodega
                + "&productoId=" + conStock + "&productoId=" + vencidoSolo);

        assertEquals(1, lista.size(), lista.toString());
        assertEquals(conStock, lista.at("/0/productoId").asLong());
        assertEquals(unidad, lista.at("/0/unidadId").asLong());
        assertEquals(3, lista.at("/0/disponible").asInt());
    }

    @Test
    void conPoliticaManualYSinContenedorElErrorEsClaro() throws Exception {
        long producto = nuevoProducto();
        recibir(producto, unidad, ubicacion, 5);
        enviar(patch("/api/v1/configuracion-empresa"), "{}", 200);
        jdbc.update("UPDATE inv_configuracion_empresa SET politica_salida = 'MANUAL' WHERE empresa_id = ?", empresa);
        try {
            JsonNode error = enviar(post("/api/v1/ventas-ajustes"), venta(producto, unidad, 1), 400);
            assertEquals("INV-016", error.get("codigoError").asText());
            assertTrue(error.get("mensaje").asText().contains("MANUAL"), error.toString());
        } finally {
            enviar(patch("/api/v1/configuracion-empresa"), "{\"politicaSalida\": \"FEFO\"}", 200);
        }
    }
}
