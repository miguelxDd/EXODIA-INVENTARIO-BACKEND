package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.TipoOperacionConversion;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

@Schema(description = "Equivalencia tal como la guarda Catálogo")
public record ActualizarProyeccionConversionRequest(
    @Positive Long productoId,
    @NotNull @Positive Long unidadOrigenId,
    @NotNull @Positive Long unidadDestinoId,
    @NotNull @Positive @Digits(integer = 12, fraction = 6) BigDecimal factor,
    @NotNull TipoOperacionConversion operacion,
    @NotNull Boolean activo,
    @NotNull @PositiveOrZero Long version
) {}
