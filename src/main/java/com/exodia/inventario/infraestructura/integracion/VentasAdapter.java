package com.exodia.inventario.infraestructura.integracion;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Puerto ACL: una salida ligada a una venta debe cuadrar con la venta que hay en Ventas. */
public interface VentasAdapter {

    void validarPedidoDespachable(Long empresaId, Long ventaId, Long bodegaId, List<LineaVentaSolicitud> lineas);

    void validarVentaFacturada(Long empresaId, Long ventaId, Long bodegaId, List<LineaVentaSolicitud> lineas);

    /** Número de la devolución aprobada que cubre lo recibido; vacío si la venta no lleva una. */
    Optional<String> recibirDevolucion(Long empresaId, Long ventaId, String referencia,
                                       List<LineaVentaSolicitud> lineas);

    void confirmarDevolucion(Long empresaId, Long ventaId, String referencia);

    record LineaVentaSolicitud(
            Long productoId,
            Long unidadId,
            BigDecimal cantidadSolicitada
    ) {}
}
