package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Motivo del cierre con faltantes")
public record CierreForzadoRequest(
        @NotBlank @Size(max = 2000) @Schema(description = "Que paso con lo que no llego") String motivo,
        @Schema(description = "Motivo de ajuste del catalogo de la empresa") Long motivoAjusteId
) {}
