package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Bodega que aún no tiene sucursal")
public record BodegaPendienteResponse(Long id, String codigo, String nombre,
                                      @Schema(description = "Las inactivas también deben asignarse")
                                      boolean activa) {
}
