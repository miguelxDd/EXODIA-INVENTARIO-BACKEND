package com.exodia.inventario.interfaz.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record LiberarInspeccionRequest(@NotNull @Positive Long ordenId, @NotBlank @Size(max = 200) String motivo,
                                       @NotEmpty @Size(max = 500) List<@NotNull @Valid Linea> lineas) {

    public record Linea(@NotNull @Positive Long productoId, @NotNull @Positive BigDecimal cantidad) {}
}
