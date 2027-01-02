package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Consumos en consignacion que se liquidan: pasan a ser compra de la empresa")
public record LiquidarConsignacionRequest(
        @NotBlank @Size(max = 50) @Pattern(regexp = "[A-Za-z0-9._:-]+") @Schema(description = "Referencia de la liquidacion en Compras") String referencia,
        @Positive @Schema(description = "Si se envia, todos los consumos deben ser de este proveedor") Long proveedorId,
        @Valid @Schema(description = "Documento del proveedor, si ya lo emitio") DocumentoRequest documento,
        @NotEmpty @Size(max = 500) List<@NotNull @Valid Linea> movimientos
) {
    public record Linea(
            @NotNull @Positive Long movimientoId,
            @NotNull @Positive @Digits(integer = 12, fraction = 6)
            @Schema(description = "Precio pactado por unidad base, sin IVA") BigDecimal precioUnitario,
            @Schema(description = "Si se envia y una devolucion la cambio, se rechaza") BigDecimal cantidadBase) {

        public Linea(Long movimientoId, BigDecimal precioUnitario) {
            this(movimientoId, precioUnitario, null);
        }
    }
}
