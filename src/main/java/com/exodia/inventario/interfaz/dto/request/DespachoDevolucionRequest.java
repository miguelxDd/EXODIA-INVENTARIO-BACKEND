package com.exodia.inventario.interfaz.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** De qué contenedores sale, en la unidad de cada uno: la suma por producto es la de la devolución. */
public record DespachoDevolucionRequest(@NotEmpty @Size(max = 500) List<@NotNull @Valid Linea> lineas) {

    public record Linea(@NotNull @Positive Long contenedorId,
                        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 18, fraction = 6)
                        BigDecimal cantidad) {}
}
