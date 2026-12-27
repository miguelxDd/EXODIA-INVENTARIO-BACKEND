package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.TipoMerma;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Peticion para actualizar configuracion de merma")
public record ActualizarConfigMermaRequest(
    @Schema(description = "Tipo de merma") TipoMerma tipoMerma,
    @jakarta.validation.constraints.DecimalMin("0") @jakarta.validation.constraints.DecimalMax("100") @Schema(description = "Porcentaje de merma permitido") BigDecimal porcentajeMerma,
    @jakarta.validation.constraints.PositiveOrZero @Schema(description = "Cantidad fija de merma permitida") BigDecimal cantidadFijaMerma,
    @jakarta.validation.constraints.PositiveOrZero @Schema(description = "Frecuencia en dias para revision") Integer frecuenciaDias,
    @Schema(description = "Campos a vaciar: porcentajeMerma, cantidadFijaMerma, frecuenciaDias")
    java.util.Set<String> limpiar
) {
    public ActualizarConfigMermaRequest(TipoMerma tipoMerma, java.math.BigDecimal porcentajeMerma,
                                        java.math.BigDecimal cantidadFijaMerma, Integer frecuenciaDias) {
        this(tipoMerma, porcentajeMerma, cantidadFijaMerma, frecuenciaDias, null);
    }
}
