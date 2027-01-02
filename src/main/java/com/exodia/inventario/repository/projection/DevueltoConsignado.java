package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record DevueltoConsignado(long movimientoId, long productoId, long proveedorId, BigDecimal cantidad,
                                 OffsetDateTime fecha, String numero) {}
