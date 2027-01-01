package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record ConsumoConsignacionResponse(
        Long movimientoId, Long productoId,
        @Schema(description = "Cantidad consumida en la unidad base") BigDecimal cantidadBase,
        OffsetDateTime fecha,
        @Schema(description = "Dueño de la mercadería") Long proveedorId) {}
