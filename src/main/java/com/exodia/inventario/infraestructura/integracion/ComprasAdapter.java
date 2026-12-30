package com.exodia.inventario.infraestructura.integracion;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Puerto hacia Compras: consulta de la orden y registro de la recepción física contra ella.
 */
public interface ComprasAdapter {

    OrdenCompra consultarOrden(Long empresaId, Long ordenCompraId);

    /** La recepción ya quedó guardada en Inventario. */
    void confirmarRecepcion(Long empresaId, Long ordenCompraId, String claveComando);

    /**
     * Idempotente: la misma {@code claveComando} produce la misma recepción en Compras.
     * Compras rechaza una bodega de otra sucursal que la del destino de la orden.
     * Devuelve por producto el costo de entrada que fija Compras.
     */
    Map<Long, BigDecimal> registrarRecepcion(Long empresaId, Long ordenCompraId, String claveComando,
                            Long proveedorId, Long bodegaId, List<LineaRecepcionCompra> lineas);

    /** Números de las órdenes en borrador, aprobadas o parciales que reciben en la bodega. */
    List<String> ordenesAbiertas(Long empresaId, Long bodegaId);

    /** Las aprobadas que aún no salen de la bodega. */
    List<Devolucion> devolucionesPorDespachar(Long empresaId);

    Devolucion devolucion(Long empresaId, Long id);

    /** Va dentro de la transacción que descuenta el stock: si Compras no la acepta, no hay salida. */
    void despacharDevolucion(Long empresaId, Long id, String claveComando, Map<Long, BigDecimal> costos);

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    record Devolucion(Long id, String numero, String ordenNumero, Long proveedorId, Long bodegaId, String motivo,
                      String estado, List<LineaDevolucion> lineas) {}

    /** En unidad base. */
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    record LineaDevolucion(Long productoId, Long unidadBaseId, BigDecimal cantidad) {}

    record OrdenCompra(Long id, Long proveedorId, String estado, List<LineaOrden> lineas, String numero) {
        public OrdenCompra(Long id, Long proveedorId, String estado, List<LineaOrden> lineas) {
            this(id, proveedorId, estado, lineas, null);
        }

        public boolean admiteRecepciones() {
            return "APROBADA".equals(estado) || "PARCIAL".equals(estado);
        }
    }

    /** En unidad base; {@code unidadBaseId} es nulo en órdenes anteriores a las presentaciones. */
    record LineaOrden(Long productoId, BigDecimal saldoBase, BigDecimal precioBase, Long unidadBaseId) {
        public LineaOrden(Long productoId, BigDecimal saldoBase, BigDecimal precioBase) {
            this(productoId, saldoBase, precioBase, null);
        }

        public LineaOrden(Long productoId, BigDecimal saldoBase) {
            this(productoId, saldoBase, null, null);
        }
    }

    record LineaRecepcionCompra(Long productoId, BigDecimal cantidad) {}
}
