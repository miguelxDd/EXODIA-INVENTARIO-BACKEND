package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Alta de un motivo de ajuste")
public record CrearMotivoAjusteRequest(
        @NotBlank @Size(max = 30) @Schema(description = "Codigo unico en la empresa") String codigo,
        @NotBlank @Size(max = 100) @Schema(description = "Nombre") String nombre,
        @Size(max = 500) @Schema(description = "Descripcion") String descripcion
) {}
