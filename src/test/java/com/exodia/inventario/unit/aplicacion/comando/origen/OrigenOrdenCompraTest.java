package com.exodia.inventario.unit.aplicacion.comando.origen;

import com.exodia.inventario.aplicacion.comando.origen.OrigenOrdenCompra;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter.LineaOrden;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter.LineaRecepcionCompra;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter.OrdenCompra;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.request.RecepcionLineaRequest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class OrigenOrdenCompraTest {

    @Mock private ComprasAdapter compras;
    @Mock private com.exodia.inventario.aplicacion.consulta.Rotulos rotulos;
    @InjectMocks private OrigenOrdenCompra origen;

    private static RecepcionLineaRequest linea(long producto, String cantidad, Long proveedor) {
        return new RecepcionLineaRequest(producto, 1L, 1L, new BigDecimal(cantidad), null, null, null, null,
                proveedor, null);
    }

    private static CrearRecepcionRequest pedido(Long proveedor, RecepcionLineaRequest... lineas) {
        return new CrearRecepcionRequest(1L, "ORDEN_COMPRA", 5L, proveedor, null, List.of(lineas));
    }

    private OrdenCompra orden(String estado) {
        return new OrdenCompra(5L, 9L, estado, List.of(
                new LineaOrden(11L, new BigDecimal("10")), new LineaOrden(12L, new BigDecimal("4"))));
    }

    @Test
    void tomaElProveedorDeLaOrdenSiLaRecepcionNoLoTrae() {
        when(compras.consultarOrden(1L, 5L)).thenReturn(orden("APROBADA"));
        assertEquals(9L, origen.preparar(1L, pedido(null, linea(11L, "3", null))).proveedorId());
    }

    @Test
    void aceptaOrdenParcialYProveedorCoincidente() {
        when(compras.consultarOrden(1L, 5L)).thenReturn(orden("PARCIAL"));
        assertEquals(9L, origen.preparar(1L, pedido(9L, linea(11L, "3", 9L))).proveedorId());
    }

    @Test
    void rechazaProveedorDistintoAlDeLaOrden() {
        when(compras.consultarOrden(1L, 5L)).thenReturn(orden("APROBADA"));
        assertThrows(OperacionInvalidaException.class, () -> origen.preparar(1L, pedido(8L, linea(11L, "3", null))));
        assertThrows(OperacionInvalidaException.class, () -> origen.preparar(1L, pedido(null, linea(11L, "3", 8L))));
    }

    @Test
    void rechazaProductosAjenosYOrdenesSinRecepcion() {
        when(compras.consultarOrden(1L, 5L)).thenReturn(orden("APROBADA"));
        assertThrows(OperacionInvalidaException.class, () -> origen.preparar(1L, pedido(null, linea(99L, "1", null))));
        for (String estado : List.of("BORRADOR", "RECIBIDA", "CANCELADA")) {
            when(compras.consultarOrden(1L, 5L)).thenReturn(orden(estado));
            assertThrows(OperacionInvalidaException.class, () -> origen.preparar(1L, pedido(null, linea(11L, "1", null))));
        }
    }

    @Test
    void elCostoEsElPrecioPorUnidadBaseYSeExigeEsaUnidad() {
        var caja = new OrdenCompra(5L, 9L, "APROBADA", List.of(
                new LineaOrden(11L, new BigDecimal("48"), BigDecimal.ONE, 1L)));
        when(compras.consultarOrden(1L, 5L)).thenReturn(caja);
        assertEquals(0, BigDecimal.ONE.compareTo(
                origen.preparar(1L, pedido(null, linea(11L, "48", null))).costos().get(11L)));
        assertTrue(origen.preparar(1L, pedido(null, linea(11L, "48", null))).costoObligatorio());
        var otraUnidad = new RecepcionLineaRequest(11L, 2L, 1L, BigDecimal.ONE, null, null, null, null, null, null);
        assertThrows(OperacionInvalidaException.class, () -> origen.preparar(1L, pedido(null, otraUnidad)));
    }

    @Test
    void exigeReferenciaDeOrigen() {
        var sinReferencia = new CrearRecepcionRequest(1L, "ORDEN_COMPRA", null, null, null, List.of(linea(11L, "1", null)));
        assertThrows(OperacionInvalidaException.class, () -> origen.preparar(1L, sinReferencia));
    }

    @Test
    void confirmaSumandoLasLineasDelMismoProducto() {
        var request = pedido(null, linea(11L, "3", null), linea(12L, "1", null), linea(11L, "2.5", null));
        origen.confirmar(1L, "clave-0001", request, 9L);
        verify(compras).registrarRecepcion(1L, 5L, "clave-0001", 9L, 1L, List.of(
                new LineaRecepcionCompra(11L, new BigDecimal("5.5")), new LineaRecepcionCompra(12L, new BigDecimal("1"))));
    }
}
