package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "Bodega inicial de una empresa recién creada")
public record AsegurarBodegaRequest(
        @Positive Long sucursalId,
        @NotBlank @Size(max = 30) String codigo,
        @NotBlank @Size(max = 200) String nombre) {
}
