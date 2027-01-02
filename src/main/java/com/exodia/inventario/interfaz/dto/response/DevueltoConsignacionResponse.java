package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record DevueltoConsignacionResponse(Long movimientoId, Long productoId, BigDecimal cantidadBase,
                                           OffsetDateTime fecha, Long proveedorId, String numero) {}
