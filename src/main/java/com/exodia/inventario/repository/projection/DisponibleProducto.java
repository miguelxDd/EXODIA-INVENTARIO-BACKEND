package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;

public record DisponibleProducto(Long productoId, Long unidadId, BigDecimal disponible) {}
