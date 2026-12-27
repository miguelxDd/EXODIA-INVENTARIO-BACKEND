package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record CrearCambioUnidadRequest(
        @NotNull Long productoId,
        @NotNull @Valid UnidadAnterior unidadAnterior,
        @NotNull @Valid UnidadNueva unidadNueva,
        @Schema(description = "Unidades nuevas en 1 unidad anterior; entre unidades de una magnitud se recalcula")
        @NotNull @Positive @DecimalMax("999999999") BigDecimal factor,
        Long presentacionAnteriorId,
        List<Map<String, Object>> presentaciones,
        List<Map<String, Object>> preciosNuevos) {

    public record UnidadAnterior(@NotNull Long id, @Positive BigDecimal factorReferencia) {}

    public record UnidadNueva(@NotNull Long id, @Positive BigDecimal factorReferencia,
                              @Min(0) @Max(6) Integer decimales) {}
}
