package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record AsignarSucursalRequest(
        @Schema(description = "Sucursal activa de la empresa")
        @NotNull(message = "Elige la sucursal")
        Long sucursalId) {
}
