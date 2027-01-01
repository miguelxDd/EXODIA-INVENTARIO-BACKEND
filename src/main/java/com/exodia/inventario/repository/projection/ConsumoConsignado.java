package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record ConsumoConsignado(long movimientoId, long contenedorId, long productoId, long proveedorId,
                                BigDecimal cantidad, OffsetDateTime fecha) {}
