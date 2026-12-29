package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class StandbyIntegrationTest extends EscenarioCoberturaBase {

    @org.junit.jupiter.api.BeforeEach
    void comoAdministrador() {
        autenticarAdministrador(empresa);
    }

    @Override
    protected long empresaDelEscenario() {
        return 7102L;
    }

    private JsonNode ubicacionesDe(long deBodega) throws Exception {
        return obtener("/api/v1/ubicaciones?bodegaId=" + deBodega);
    }

    private long standbyDe(long deBodega) throws Exception {
        return obtener("/api/v1/bodegas/" + deBodega).get("ubicacionStandbyId").asLong();
    }

    @Test
    void unaBodegaNuevaNaceConStandbyYTemporalSiEsDeProductoTerminado() throws Exception {
        assertTrue(standbyDe(bodega) > 0);

        long terminado = enviar(post("/api/v1/bodegas"), """
                {"codigo": "PT-%s", "nombre": "Terminado", "esProductoTerminado": true}
                """.formatted(sufijo()), 201).get("id").asLong();

        var tipos = new ArrayList<String>();
        ubicacionesDe(terminado).forEach(u -> tipos.add(u.get("tipoUbicacion").asText()));
        assertTrue(tipos.contains("STANDBY") && tipos.contains("TEMPORAL"), tipos.toString());
    }

    @Test
    void enviarAStandbySacaElContenedorDeLaVentaYSacarloLoDevuelve() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, ubicacion, 8);

        JsonNode movido = enviar(post("/api/v1/movimientos/contenedores/" + contenedor + "/enviar-standby"),
                "{}", 200, 201);
        assertEquals("EN_STANDBY", movido.get("estadoNuevo").asText());
        enviar(post("/api/v1/ventas-ajustes"), venta(producto, unidad, 1), 422);
        assertStock(contenedor, 8);

        enviar(post("/api/v1/movimientos/contenedores/" + contenedor + "/sacar-standby"),
                "{\"ubicacionDestinoId\": " + ubicacion + "}", 200, 201);
        enviar(post("/api/v1/ventas-ajustes"), venta(producto, unidad, 1), 201);
        assertStock(contenedor, 7);
    }

    @Test
    void loQueEstaEnUbicacionSinPickingOEnStandbyNoSeDespacha() throws Exception {
        long producto = nuevoProducto();
        long bloqueada = crearUbicacion(bodega, "GENERAL", false);
        long enBloqueada = recibir(producto, unidad, bloqueada, 5);
        long enStandby = recibir(producto, unidad, standbyDe(bodega), 5);

        enviar(post("/api/v1/ventas-ajustes"), venta(producto, unidad, 1), 422);
        long orden = crearPicking(producto, unidad, 1, null).get("id").asLong();
        enviar(patch("/api/v1/picking/" + orden + "/ejecutar"), null, 422);

        JsonNode error = enviar(post("/api/v1/ventas-ajustes"), """
                {"bodegaId": %d, "ventaId": %d, "lineas": [{"productoId": %d, "unidadId": %d, "cantidad": 1,
                 "contenedorId": %d}]}
                """.formatted(bodega, nuevoProducto(), producto, unidad, enBloqueada), 400, 409, 422);
        assertTrue(error.get("mensaje").asText().contains("no permite picking"), error.toString());
        assertStock(enBloqueada, 5);
        assertStock(enStandby, 5);
    }

    @Test
    void desdeStandbySeTrasladaPorContenedorPeroNoPorProducto() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, unidad, standbyDe(bodega), 6);
        long destino = crearBodega();
        long ubicacionDestino = crearUbicacion(destino, "GENERAL", true);

        long porProducto = traslado(destino, "POR_PRODUCTO", producto, null, 2);
        enviar(patch("/api/v1/transferencias/" + porProducto + "/confirmar"), null, 200);
        enviar(patch("/api/v1/transferencias/" + porProducto + "/despachar"), null, 400);
        assertStock(contenedor, 6);

        long porContenedor = traslado(destino, "POR_CONTENEDOR", producto, contenedor, 6);
        enviar(patch("/api/v1/transferencias/" + porContenedor + "/confirmar"), null, 200);
        enviar(patch("/api/v1/transferencias/" + porContenedor + "/despachar"), null, 200);
        enviar(patch("/api/v1/transferencias/" + porContenedor + "/recibir"), """
                {"ubicacionDestinoId": %d, "contenedores": [{"contenedorId": %d}]}
                """.formatted(ubicacionDestino, contenedor), 200);
        assertStock(contenedor, 6);
        assertEquals(ubicacionDestino, obtener("/api/v1/inventario/stock/consolidado?bodegaId=" + destino)
                .at("/contenido/0/ubicacionId").asLong());
    }

    private long traslado(long destino, String tipo, long producto, Long contenedor, int cantidad) throws Exception {
        return enviar(post("/api/v1/transferencias"), """
                {"bodegaOrigenId": %d, "bodegaDestinoId": %d, "tipoTransferencia": "%s", "lineas": [{"productoId": %d,
                 "unidadId": %d, "cantidadSolicitada": %d, "contenedorId": %s}]}
                """.formatted(bodega, destino, tipo, producto, unidad, cantidad, contenedor), 201).get("id").asLong();
    }

    @Test
    void laBodegaAceptaOtraUbicacionDeStandbySoloSiEsSuya() throws Exception {
        long propia = crearUbicacion(bodega, "GENERAL", true);
        long otraBodega = crearBodega();
        long ajena = crearUbicacion(otraBodega, "GENERAL", true);

        enviar(patch("/api/v1/bodegas/" + bodega), "{\"ubicacionStandbyId\": " + ajena + "}", 404);
        enviar(patch("/api/v1/bodegas/" + bodega), "{\"ubicacionStandbyId\": " + propia + "}", 200);
        assertEquals(propia, standbyDe(bodega));

        long producto = nuevoProducto();
        recibir(producto, unidad, propia, 3);
        enviar(post("/api/v1/ventas-ajustes"), venta(producto, unidad, 1), 422);

        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (7103, 'COB-7103', 'Ajena') "
                + "ON CONFLICT DO NOTHING");
        autenticarEmpresa(7103L);
        long miEmpresa = empresa;
        empresa = 7103L;
        enviar(patch("/api/v1/bodegas/" + bodega), "{\"ubicacionStandbyId\": " + propia + "}", 404);
        empresa = miEmpresa;
    }
}
