package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Cambios de un motivo de ajuste; el codigo no cambia")
public record ActualizarMotivoAjusteRequest(
        @Size(min = 1, max = 100) @Schema(description = "Nombre") String nombre,
        @Size(max = 500) @Schema(description = "Descripcion") String descripcion
) {}
