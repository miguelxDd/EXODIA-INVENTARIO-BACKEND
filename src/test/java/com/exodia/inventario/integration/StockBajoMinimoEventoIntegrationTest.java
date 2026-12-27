package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.MaximoMinimoService;
import com.exodia.inventario.aplicacion.comando.RecalculoMaximoMinimo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import com.exodia.inventario.interfaz.dto.request.ActualizarMaximoMinimoRequest;
import com.exodia.inventario.repository.extension.MaximoMinimoRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static com.exodia.inventario.domain.enums.TipoOperacionCodigo.AJUSTE_NEGATIVO;
import static com.exodia.inventario.domain.enums.TipoOperacionCodigo.AJUSTE_POSITIVO;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class StockBajoMinimoEventoIntegrationTest extends EventosNotificacionesBase {

    private static final String TIPO = "inventario.stock.bajo-minimo";
    private static final long PRODUCTO = 7001;

    @Autowired private MaximoMinimoRepository reglas;
    @Autowired private RecalculoMaximoMinimo recalculo;
    @Autowired private MaximoMinimoService maximos;
    @Autowired private com.exodia.inventario.infraestructura.integracion.FichasProducto fichas;

    private MaximoMinimo regla(Escenario e, String minimo) {
        return reglas.save(MaximoMinimo.builder().empresa(e.empresa()).productoId(PRODUCTO).bodega(e.bodega())
                .unidad(e.unidad()).stockMinimo(new BigDecimal(minimo)).stockMaximo(new BigDecimal("100")).build());
    }

    @Test
    void avisaAlCruzarUnaSolaVezYSeRearmaAlVolverASubir() {
        var e = escenario();
        jdbc.update("INSERT INTO inv_fichas_producto VALUES (?, ?, 'CAFE-250', 'Café molido 250 g')",
                e.empresa().getId(), PRODUCTO);
        regla(e, "10");
        Contenedor c = contenedor(e, PRODUCTO, null, "20");
        assertTrue(eventos(e, TIPO).isEmpty());

        mover(c, AJUSTE_NEGATIVO, "15");
        mover(c, AJUSTE_NEGATIVO, "2");
        assertEquals(1, eventos(e, TIPO).size());

        var sobre = eventos(e, TIPO).getFirst();
        assertEquals("inventario", sobre.get("origen").asText());
        assertEquals(1, sobre.get("versionEsquema").asInt());
        var datos = sobre.get("datos");
        var campos = new ArrayList<String>();
        datos.fieldNames().forEachRemaining(campos::add);
        assertEquals(List.of("productoId", "producto", "sku", "bodegaId", "bodega", "existencia", "minimo", "unidad"),
                campos);
        assertEquals(PRODUCTO, datos.get("productoId").asLong());
        assertEquals("Café molido 250 g", datos.get("producto").asText());
        assertEquals("CAFE-250", datos.get("sku").asText());
        assertEquals(e.bodega().getId(), datos.get("bodegaId").asLong());
        assertEquals("Bodega central", datos.get("bodega").asText());
        assertEquals("5", datos.get("existencia").asText());
        assertEquals("10", datos.get("minimo").asText());
        assertEquals("und", datos.get("unidad").asText());

        mover(c, AJUSTE_POSITIVO, "7");
        mover(c, AJUSTE_NEGATIVO, "1");
        assertEquals(2, eventos(e, TIPO).size());
    }

    @Test
    void evaluaElEfectoNetoYNoAnotaNadaSiLaTransaccionSeDeshace() {
        var e = escenario();
        regla(e, "10");
        Contenedor c = contenedor(e, PRODUCTO, null, "20");

        en(() -> {
            mover(c, AJUSTE_NEGATIVO, "15");
            mover(c, AJUSTE_POSITIVO, "15");
        });
        assertThrows(IllegalStateException.class, () -> en(() -> {
            mover(c, AJUSTE_NEGATIVO, "15");
            throw new IllegalStateException("se deshace");
        }));
        assertTrue(eventos(e, TIPO).isEmpty());

        mover(c, AJUSTE_NEGATIVO, "15");
        assertEquals(1, eventos(e, TIPO).size());
        var datos = eventos(e, TIPO).getFirst().get("datos");
        assertEquals("Producto sin ficha en Inventario", datos.get("producto").asText());
        assertEquals(PRODUCTO, datos.get("productoId").asLong());
        assertFalse(datos.has("sku"));
    }

    @Test
    void conSoloElSkuEnLaFichaElProductoLlevaElSku() {
        var e = escenario();
        fichas.recordar(e.empresa().getId(), PRODUCTO, "CAFE-250", null);
        regla(e, "10");
        mover(contenedor(e, PRODUCTO, null, "20"), AJUSTE_NEGATIVO, "15");

        assertEquals("CAFE-250", eventos(e, TIPO).getFirst().at("/datos/producto").asText());
        assertEquals("CAFE-250", eventos(e, TIPO).getFirst().at("/datos/sku").asText());
    }

    @Test
    void dosMovimientosSimultaneosQueCruzanJuntosAvisanUnaVez() throws Exception {
        var e = escenario();
        regla(e, "10");
        var cajas = List.of(contenedor(e, PRODUCTO, null, "10"), contenedor(e, PRODUCTO, null, "10"));
        var ambosEscribieron = new CyclicBarrier(2);
        var hilos = Executors.newFixedThreadPool(2);
        try {
            // SALIDA_MOVIMIENTO no bloquea el costo: solo el bloqueo de la regla los ordena.
            var tareas = cajas.stream().<Future<?>>map(caja -> hilos.submit(() -> en(() -> {
                operaciones.crearOperacion(caja, TipoOperacionCodigo.SALIDA_MOVIMIENTO, new BigDecimal("6"), "a la vez");
                try {
                    ambosEscribieron.await(10, TimeUnit.SECONDS);
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }))).toList();
            for (var tarea : tareas) tarea.get(30, TimeUnit.SECONDS);
        } finally {
            hilos.shutdownNow();
        }
        assertEquals(1, eventos(e, TIPO).size());
        assertEquals("8", eventos(e, TIPO).getFirst().at("/datos/existencia").asText());
    }

    @Test
    void elRecalculoNoRepiteElAvisoYCambiarElMinimoLoRearma() {
        var e = escenario();
        contenedor(e, PRODUCTO, null, "5");
        var regla = regla(e, "10");

        recalculo.recalcular(e.empresa().getId(), null, null);
        recalculo.recalcular(e.empresa().getId(), null, null);
        assertEquals(1, eventos(e, TIPO).size());

        maximos.actualizar(e.empresa().getId(), regla.getId(),
                new ActualizarMaximoMinimoRequest(new BigDecimal("8"), null, null));
        recalculo.recalcular(e.empresa().getId(), null, null);
        assertEquals(2, eventos(e, TIPO).size());
    }
}
