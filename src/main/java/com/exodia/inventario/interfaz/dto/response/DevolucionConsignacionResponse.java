package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record DevolucionConsignacionResponse(Long id, String numero, Long bodegaId, Long proveedorId,
                                             List<Linea> lineas) {

    public record Linea(Long movimientoId, Long contenedorId, Long productoId, BigDecimal cantidad) {}
}
