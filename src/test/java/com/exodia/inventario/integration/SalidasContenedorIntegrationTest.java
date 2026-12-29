package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class SalidasContenedorIntegrationTest extends EscenarioCoberturaBase {

    @BeforeEach
    void comoAdministrador() {
        autenticarAdministrador(empresa);
    }

    @Override
    protected long empresaDelEscenario() {
        return 7131L;
    }

    @Test
    void cadaContenedorDiceQueOperacionesPuedenSacarDeEl() throws Exception {
        long producto = nuevoProducto();
        long libre = recibir(producto, unidad, ubicacion, 5);
        long enStandby = recibir(producto, unidad, standby(), 5);
        long sinPicking = recibir(producto, unidad, crearUbicacion(bodega, "GENERAL", false), 5);
        long enCuarentena = recibir(producto, unidad, ubicacion, 5);
        jdbc.update("UPDATE inv_ubicaciones SET tipo_zona = 'CUARENTENA' WHERE id = ?", nuevaUbicacionDe(enCuarentena));
        long vencido = recibir(producto, unidad, ubicacion, 5);
        jdbc.update("UPDATE inv_contenedores SET fecha_vencimiento = CURRENT_DATE - 2 WHERE id = ?", vencido);
        long movidoAStandby = recibir(producto, unidad, ubicacion, 5);
        enviar(post("/api/v1/movimientos/contenedores/" + movidoAStandby + "/enviar-standby"), "{}", 200, 201);

        permite(libre, true, true, true, true);
        permite(enStandby, false, true, true, true);
        permite(sinPicking, false, true, true, true);
        permite(enCuarentena, false, true, true, true);
        permite(vencido, false, true, true, true);
        permite(movidoAStandby, false, false, false, false);

        assertTrue(motivo(enStandby, "venta").contains("standby"));
        assertTrue(motivo(sinPicking, "venta").contains("no permite picking"));
        assertTrue(motivo(enCuarentena, "venta").contains("cuarentena"));
        assertTrue(motivo(vencido, "venta").contains("vencio"));
        assertTrue(motivo(movidoAStandby, "traslado").contains("EN_STANDBY"));
    }

    @Test
    void unContenedorTodoReservadoNoSaleYLaMermaPuedeExigirApartado() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 5);
        enviar(post("/api/v1/reservas"), """
                {"contenedorId": %d, "cantidadReservada": 5, "tipoReferencia": "VENTA", "referenciaId": %d}
                """.formatted(contenedor, nuevoProducto()), 201);
        permite(contenedor, false, false, false, false);
        assertTrue(motivo(contenedor, "venta").contains("reservado"));

        long otro = recibir(producto, unidad, ubicacion, 5);
        jdbc.update("INSERT INTO inv_config_almacen (empresa_id, merma_exige_apartar) VALUES (?, true) "
                + "ON CONFLICT (empresa_id) DO UPDATE SET merma_exige_apartar = true", empresa);
        try {
            permite(otro, true, true, true, false);
            assertTrue(motivo(otro, "merma").contains("apartar"));
        } finally {
            jdbc.update("UPDATE inv_config_almacen SET merma_exige_apartar = false WHERE empresa_id = ?", empresa);
        }
    }

    private long standby() throws Exception {
        return obtener("/api/v1/bodegas/" + bodega).get("ubicacionStandbyId").asLong();
    }

    /** Deja el contenedor solo en una ubicación propia para cambiarle la zona sin tocar a los demás. */
    private long nuevaUbicacionDe(long contenedor) throws Exception {
        long nueva = crearUbicacion(bodega, "GENERAL", true);
        jdbc.update("UPDATE inv_contenedores SET ubicacion_id = ? WHERE id = ?", nueva, contenedor);
        return nueva;
    }

    private JsonNode salidas(long contenedor) throws Exception {
        for (JsonNode fila : obtener("/api/v1/inventario/stock/consolidado?tamanio=100&bodegaId=" + bodega)
                .get("contenido")) {
            if (fila.get("contenedorId").asLong() == contenedor) return fila.get("salidas");
        }
        throw new AssertionError("No está el contenedor " + contenedor);
    }

    private String motivo(long contenedor, String operacion) throws Exception {
        return salidas(contenedor).get(operacion).get("motivo").asText();
    }

    private void permite(long contenedor, boolean venta, boolean traslado, boolean ajuste, boolean merma)
            throws Exception {
        var salidas = salidas(contenedor);
        String detalle = contenedor + " " + salidas;
        assertEquals(venta, salidas.at("/venta/permitida").asBoolean(), detalle);
        assertEquals(traslado, salidas.at("/traslado/permitida").asBoolean(), detalle);
        assertEquals(ajuste, salidas.at("/ajuste/permitida").asBoolean(), detalle);
        assertEquals(merma, salidas.at("/merma/permitida").asBoolean(), detalle);
    }
}
