package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Diferencia de costo que Compras fija al conciliar una factura")
public record CrearAjusteCostoRequest(
        @NotNull @Positive Long ordenId,
        @NotNull @Valid DocumentoRequest documento,
        Long proveedorId,
        @Size(max = 250) String proveedorNombre,
        @Size(max = 128) @Schema(description = "Clave del ajuste que se deshace; las líneas se ignoran salvo el producto")
        String revierte,
        @NotEmpty @Size(max = 500) List<@Valid Linea> lineas) {

    public record Linea(
            @NotNull @Positive Long productoId,
            @NotNull @Positive @Schema(description = "Unidad base en la que viene la cantidad") Long unidadId,
            @NotNull @Positive BigDecimal cantidad,
            @NotNull @Digits(integer = 16, fraction = 2) BigDecimal diferencia) {}
}
