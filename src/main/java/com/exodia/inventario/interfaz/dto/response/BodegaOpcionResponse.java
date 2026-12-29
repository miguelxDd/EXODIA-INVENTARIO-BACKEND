package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Bodega para un selector")
public record BodegaOpcionResponse(
        Long id,
        String codigo,
        String nombre,
        @Schema(description = "Sucursal efectiva: una bodega sin asignar es de la casa matriz") Long sucursalId) {
}
