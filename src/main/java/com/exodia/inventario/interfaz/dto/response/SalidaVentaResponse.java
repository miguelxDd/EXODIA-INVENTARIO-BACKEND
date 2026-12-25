package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record SalidaVentaResponse(long empresaId, long ventaId, List<Linea> lineas) {
    public record Linea(long productoId, long unidadId, BigDecimal cantidad) {}
}
