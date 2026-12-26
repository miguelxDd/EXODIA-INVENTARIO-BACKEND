package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Cierre de inventario del ejercicio (art. 142)")
public record CrearCierreRequest(
        @NotNull @Positive Integer ejercicio,
        @NotNull LocalDate fechaCorte,
        @NotEmpty @Schema(description = "Conteos fisicos ya aplicados") List<@NotNull Long> conteoIds,
        @Valid @Schema(description = "Motivo por producto con diferencia") List<@NotNull Justificacion> justificaciones,
        @Size(max = 2000) String comentarios) {

    public record Justificacion(@NotNull Long productoId, @NotBlank @Size(max = 500) String motivo) {}
}
