package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public record ReservarPedidoRequest(
        @NotNull Long pedidoId,
        @NotNull @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
        OffsetDateTime vigenteHasta,
        @NotEmpty @Size(max = 500) List<ReservarVentaRequest.@Valid Linea> lineas,
    @Schema(description = "Sustituye en la misma transacción lo ya apartado para el pedido") Boolean reemplazar) {}
