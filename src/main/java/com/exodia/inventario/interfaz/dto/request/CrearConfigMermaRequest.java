package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.TipoMerma;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = "Peticion para crear configuracion de merma")
public record CrearConfigMermaRequest(
    @Schema(description = "ID del producto (opcional, null = aplica a todos)") Long productoId,
    @Schema(description = "ID de la bodega (opcional, null = aplica a todas)") @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @Schema(description = "Tipo de merma") @NotNull TipoMerma tipoMerma,
    @jakarta.validation.constraints.DecimalMin("0") @jakarta.validation.constraints.DecimalMax("100") @Schema(description = "Porcentaje de merma permitido") BigDecimal porcentajeMerma,
    @jakarta.validation.constraints.PositiveOrZero @Schema(description = "Cantidad fija de merma permitida") BigDecimal cantidadFijaMerma,
    @jakarta.validation.constraints.PositiveOrZero @Schema(description = "Frecuencia en dias para revision") Integer frecuenciaDias
) {}
