package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Respuesta de registro de merma")
public record MermaResponse(
    @Schema(description = "ID") Long id,
    @Schema(description = "ID del contenedor") Long contenedorId,
    @Schema(description = "Cantidad de merma") BigDecimal cantidadMerma,
    @Schema(description = "Tipo de merma") String tipoMerma,
    @Schema(description = "Motivo estructurado de la merma") String motivoCodigo,
    @Schema(description = "Comentarios") String comentarios,
    @Schema(description = "ID de la operacion generada") Long operacionId,
    @Schema(description = "Fecha de creacion") OffsetDateTime creadoEn,
    @Schema(description = "Unidad de la cantidad") Long unidadId,
    @Schema(description = "Codigo de barras del contenedor") String contenedorCodigo,
    @Schema(description = "Producto") Long productoId,
    @Schema(description = "Bodega") Long bodegaId,
    @Schema(description = "Ubicacion de la que salio") Long ubicacionId,
    @Schema(description = "Codigo de la ubicacion") String ubicacionCodigo,
    @Schema(description = "Numero de lote") String numeroLote,
    @Schema(description = "Usuario que lo registró; nulo si no hubo usuario") Long creadoPor
) {}
