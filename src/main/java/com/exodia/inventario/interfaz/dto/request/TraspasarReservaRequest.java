package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Reparto de lo apartado para un pedido hacia una de sus ventas")
public record TraspasarReservaRequest(
    @NotNull Long ventaId,
    @NotNull @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    OffsetDateTime vigenteHasta,
    @NotEmpty @Size(max = 500) List<@Valid Linea> lineas
) {
    public record Linea(
        @Schema(description = "Referencia con la que se apartó para el pedido") @NotNull Long referenciaPedido,
        @NotNull Long referenciaVenta,
        @NotNull Long productoId,
        @NotNull Long unidadId,
        @NotNull @Positive BigDecimal cantidad,
        @Schema(description = "Contenedor elegido; en vez de lo apartado") @EnAlcance(RecursoBodega.CONTENEDOR) Long contenedorId,
        @Schema(description = "Lote elegido; en vez de lo apartado") @Size(max = 100) String numeroLote
    ) {}
}
