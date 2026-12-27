package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Sucursal a la que pertenece una bodega")
public record SucursalBodegaResponse(
    @Schema(description = "ID de la sucursal; se omite si aún no se conoce la casa matriz") Long id,
    @Schema(description = "Nombre; se omite si aún no se conoce") String nombre,
    @Schema(description = "false: la bodega no tiene sucursal asignada y cuenta como casa matriz") boolean asignada
) {}
