package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.AvisoLotesPorVencer;
import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("integration")
class LotePorVencerEventoIntegrationTest extends EventosNotificacionesBase {

    private static final String TIPO = "inventario.lote.por-vencer";
    private static final long PRODUCTO = 7101;

    @Autowired private AvisoLotesPorVencer avisos;
    @Autowired private RelojInventario reloj;

    @Test
    void avisaUnaVezPorLoteYDiaSoloLoQueTieneSaldoYVenceDentroDelPlazo() throws Exception {
        var e = escenario();
        long empresa = e.empresa().getId();
        var hoy = RelojInventario.fecha(reloj.ahora());
        jdbc.update("INSERT INTO inv_fichas_producto VALUES (?, ?, 'LECHE-1L', 'Leche entera 1 L')", empresa, PRODUCTO);
        var proximo = lote(e, PRODUCTO, "L-1", hoy.plusDays(20));
        contenedor(e, PRODUCTO, proximo, "30");
        contenedor(e, PRODUCTO, proximo, "18");
        contenedor(e, PRODUCTO, lote(e, PRODUCTO, "L-LEJOS", hoy.plusDays(400)), "5");
        var agotado = contenedor(e, PRODUCTO, lote(e, PRODUCTO, "L-AGOTADO", hoy.plusDays(5)), "5");
        mover(agotado, TipoOperacionCodigo.AJUSTE_NEGATIVO, "5");

        var hilos = Executors.newFixedThreadPool(2);
        try {
            var primera = hilos.submit(() -> avisos.avisar(empresa));
            var segunda = hilos.submit(() -> avisos.avisar(empresa));
            assertEquals(1, primera.get() + segunda.get());
        } finally {
            hilos.shutdownNow();
        }
        assertEquals(0, avisos.avisar(empresa));
        assertEquals(1, eventos(e, TIPO).size());

        var datos = eventos(e, TIPO).getFirst().get("datos");
        var campos = new ArrayList<String>();
        datos.fieldNames().forEachRemaining(campos::add);
        assertEquals(List.of("productoId", "producto", "sku", "loteId", "lote", "bodega", "fechaVencimiento",
                "diasRestantes", "cantidad", "unidad"), campos);
        assertEquals(proximo.getId(), datos.get("loteId").asLong());
        assertEquals("L-1", datos.get("lote").asText());
        assertEquals("Leche entera 1 L", datos.get("producto").asText());
        assertEquals("LECHE-1L", datos.get("sku").asText());
        assertEquals("Bodega central", datos.get("bodega").asText());
        assertEquals(hoy.plusDays(20).toString(), datos.get("fechaVencimiento").asText());
        assertEquals(20, datos.get("diasRestantes").asInt());
        assertEquals("48", datos.get("cantidad").asText());
        assertEquals("und", datos.get("unidad").asText());

        jdbc.update("UPDATE inv_avisos_lote SET fecha = fecha - 1 WHERE empresa_id = ?", empresa);
        assertEquals(1, avisos.avisar(empresa));
    }
}
