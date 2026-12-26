package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;

public record ExistenciaCorte(long productoId, Long bodegaId, long unidadId, BigDecimal cantidad,
                              BigDecimal costoUnitario, BigDecimal enTransito) {}
