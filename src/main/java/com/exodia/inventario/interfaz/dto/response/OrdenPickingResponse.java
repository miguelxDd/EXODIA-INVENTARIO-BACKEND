package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Respuesta de orden de picking")
public record OrdenPickingResponse(
    @Schema(description = "ID") Long id,
    @Schema(description = "Numero de orden") String numeroOrden,
    @Schema(description = "ID de la bodega") Long bodegaId,
    @Schema(description = "Tipo de picking") String tipoPicking,
    @Schema(description = "Tipo de referencia") String tipoReferencia,
    @Schema(description = "ID de referencia") Long referenciaId,
    @Schema(description = "Estado: PENDIENTE, PARCIAL, COMPLETADO, CERRADO o CANCELADO") String estado,
    @Schema(description = "Motivo del cierre manual") String motivoCierre,
    @Schema(description = "Comentarios") String comentarios,
    @Schema(description = "Lineas") List<PickingLineaResponse> lineas,
    @Schema(description = "Fecha de creacion") OffsetDateTime creadoEn,
    @Schema(description = "Usuario que lo registró; nulo si no hubo usuario") Long creadoPor
) {}
