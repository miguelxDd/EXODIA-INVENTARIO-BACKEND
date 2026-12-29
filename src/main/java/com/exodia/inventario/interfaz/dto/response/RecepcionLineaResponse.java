package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Linea de una recepcion")
public record RecepcionLineaResponse(
    @Schema(description = "ID de la linea") Long id,
    @Schema(description = "ID del contenedor creado") Long contenedorId,
    @Schema(description = "Codigo de barras del contenedor") String codigoBarras,
    @Schema(description = "ID del producto") Long productoId,
    @Schema(description = "ID de la unidad") Long unidadId,
    @Schema(description = "ID de la ubicacion") Long ubicacionId,
    @Schema(description = "Cantidad recibida") BigDecimal cantidad,
    @CampoDeCosto @Schema(description = "Precio unitario") BigDecimal precioUnitario,
    @Schema(description = "Numero de lote") String numeroLote,
    @Schema(description = "Fecha de vencimiento") LocalDate fechaVencimiento,
    @Schema(description = "Barcode fue generado") Boolean barcodeGenerado,
    @Schema(description = "Barcode fue reutilizado") Boolean barcodeReutilizado,
    @Schema(description = "Numero de serie") String numeroSerie,
    @Schema(description = "Marca") Long marcaId,
    @Schema(description = "Obsoleto: use paisOrigenCodigo", deprecated = true) Long origenId,
    @Schema(description = "Garantia") String infoGarantia,
    @Schema(description = "Merma registrada al recibir, en la unidad de la linea") BigDecimal cantidadMerma,
    @Schema(description = "País de origen, código CAT-020") String paisOrigenCodigo
) {}
