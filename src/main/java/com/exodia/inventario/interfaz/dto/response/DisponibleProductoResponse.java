package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Disponible vendible de un producto en una bodega, por unidad")
public record DisponibleProductoResponse(
        @Schema(description = "ID del producto") Long productoId,
        @Schema(description = "ID de la unidad") Long unidadId,
        @Schema(description = "Saldo vendible menos reservas") BigDecimal disponible
) {}
