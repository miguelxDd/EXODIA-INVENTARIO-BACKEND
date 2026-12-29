package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Rechazo de un ajuste pendiente")
public record RechazarAjusteRequest(
    @NotNull @Schema(description = "Versión del ajuste que se revisó") Long version,
    @NotBlank @Size(max = 500) @Schema(description = "Motivo del rechazo") String motivo
) {}
