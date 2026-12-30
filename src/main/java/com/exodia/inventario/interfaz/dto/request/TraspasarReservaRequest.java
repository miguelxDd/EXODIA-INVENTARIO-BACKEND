package com.exodia.inventario.interfaz.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record TraspasarReservaRequest(
        @NotNull Long ventaId,
        @NotEmpty @Size(max = 2000) List<@Valid Linea> lineas) {

    public record Linea(@NotNull Long referenciaPedido, @NotNull Long referenciaVenta) {}
}
