package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record LiberacionInspeccionResponse(List<Linea> lineas) {

    public record Linea(Long productoId, BigDecimal cantidad) {}
}
