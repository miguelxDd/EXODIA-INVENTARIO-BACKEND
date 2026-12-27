package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Contenedor y ubicacion reservados para el documento de la orden")
public record PickingReservaResponse(
    @Schema(description = "ID de la reserva") Long reservaId,
    @Schema(description = "ID del producto") Long productoId,
    @Schema(description = "ID del contenedor") Long contenedorId,
    @Schema(description = "Codigo de barras") String codigoBarras,
    @Schema(description = "ID de la ubicacion") Long ubicacionId,
    @Schema(description = "Codigo de la ubicacion") String ubicacionCodigo,
    @Schema(description = "Cantidad pendiente de surtir") BigDecimal cantidadPendiente
) {}
