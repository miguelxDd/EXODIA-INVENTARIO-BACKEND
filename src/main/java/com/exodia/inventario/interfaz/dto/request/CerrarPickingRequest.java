package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Cierre manual de una orden de picking")
public record CerrarPickingRequest(
    @Schema(description = "Motivo del cierre") @Size(max = 500) String motivo
) {}
