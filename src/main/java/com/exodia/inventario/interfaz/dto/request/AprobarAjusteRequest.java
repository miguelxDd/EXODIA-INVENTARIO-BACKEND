package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Aprobación de un ajuste pendiente")
public record AprobarAjusteRequest(
    @NotNull @Schema(description = "Versión del ajuste que se revisó") Long version
) {}
