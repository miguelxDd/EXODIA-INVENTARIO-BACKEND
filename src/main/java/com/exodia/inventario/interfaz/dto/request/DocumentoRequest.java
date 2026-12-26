package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Documento de respaldo del movimiento")
public record DocumentoRequest(
        @NotBlank @Pattern(regexp = "\\d{2}|DM|INTERNO")
        @Schema(description = "Codigo CAT-002 del MH, DM o INTERNO") String tipo,
        @NotBlank @Size(max = 100) @Schema(description = "Numero de control o codigo de generacion") String numero,
        @NotNull @Schema(description = "Fecha del documento") LocalDate fecha) {}
