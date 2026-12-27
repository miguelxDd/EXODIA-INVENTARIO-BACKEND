package com.exodia.inventario.infraestructura.integracion;

import java.math.BigDecimal;
import java.util.List;

/** Puerto ACL: una salida ligada a una venta debe cuadrar con la venta que hay en Ventas. */
public interface VentasAdapter {

    void validarPedidoDespachable(Long empresaId, Long ventaId, Long bodegaId, List<LineaVentaSolicitud> lineas);

    void validarVentaFacturada(Long empresaId, Long ventaId, Long bodegaId, List<LineaVentaSolicitud> lineas);

    record LineaVentaSolicitud(
            Long productoId,
            Long unidadId,
            BigDecimal cantidadSolicitada
    ) {}
}
