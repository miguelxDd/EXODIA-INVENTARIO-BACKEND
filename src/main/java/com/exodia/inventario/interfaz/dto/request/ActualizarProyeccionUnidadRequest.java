package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.Magnitud;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Unidad publicada por Catálogo")
public record ActualizarProyeccionUnidadRequest(
    @NotBlank @Size(max = 20) String codigo,
    @NotBlank @Size(max = 100) String nombre,
    @Size(max = 10) String abreviatura,
    @NotNull Magnitud magnitud,
    @Schema(description = "Unidades de referencia en una de esta; nulo solo en magnitud OTRA")
    @DecimalMin(value = "0", inclusive = false) @Digits(integer = 12, fraction = 12) BigDecimal factorReferencia,
    @NotNull @Min(0) @Max(6) Integer decimales,
    @NotNull Boolean activo,
    @Schema(description = "Versión en Catálogo; una que no sea mayor que la guardada se ignora")
    @NotNull @Min(0) Long version,
    @Schema(description = "Código de unidad de Hacienda; si no viene se conserva el guardado") Integer codigoMh
) {}
