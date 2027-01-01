package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record LiquidacionConsignacionResponse(Long liquidacionId, BigDecimal total, List<Linea> lineas) {

    public record Linea(Long movimientoId, Long productoId, BigDecimal cantidadBase, BigDecimal importe) {}
}
