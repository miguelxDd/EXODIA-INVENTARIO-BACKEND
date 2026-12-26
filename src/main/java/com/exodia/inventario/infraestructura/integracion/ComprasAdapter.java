package com.exodia.inventario.infraestructura.integracion;

import java.math.BigDecimal;
import java.util.List;

/**
 * Puerto hacia Compras: consulta de la orden y registro de la recepción física contra ella.
 */
public interface ComprasAdapter {

    OrdenCompra consultarOrden(Long empresaId, Long ordenCompraId);

    /**
     * Idempotente: la misma {@code claveComando} produce la misma recepción en Compras.
     */
    void registrarRecepcion(Long empresaId, Long ordenCompraId, String claveComando,
                            Long proveedorId, List<LineaRecepcionCompra> lineas);

    record OrdenCompra(Long id, Long proveedorId, String estado, List<LineaOrden> lineas) {
        public boolean admiteRecepciones() {
            return "APROBADA".equals(estado) || "PARCIAL".equals(estado);
        }
    }

    record LineaOrden(Long productoId, BigDecimal saldo, BigDecimal precioUnitario) {
        public LineaOrden(Long productoId, BigDecimal saldo) {
            this(productoId, saldo, null);
        }
    }

    record LineaRecepcionCompra(Long productoId, BigDecimal cantidad) {}
}
