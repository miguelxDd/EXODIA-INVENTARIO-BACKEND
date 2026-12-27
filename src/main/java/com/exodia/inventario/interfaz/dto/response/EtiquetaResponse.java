package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Etiqueta operativa lista para reimpresion")
public record EtiquetaResponse(
        @Schema(description = "Tipo de etiqueta") String tipoEtiqueta,
        @Schema(description = "ID de la entidad etiquetada") Long entidadId,
        @Schema(description = "Codigo de barras a imprimir") String codigoBarras,
        @Schema(description = "Titulo principal") String titulo,
        @Schema(description = "Subtitulo descriptivo") String subtitulo,
        @Schema(description = "Detalles visibles en la etiqueta") List<String> detalles,
        @Schema(description = "Plantilla ZPL generada") String zpl,
        @Schema(description = "SVG de la etiqueta con el codigo real") String svgVistaPrevia,
        @Schema(description = "CODE_128, QR, GS1_128, ITF_14 o GS1_DATA_MATRIX") String simbologia,
        @Schema(description = "Lo que lleva el simbolo: el codigo, el enlace al ERP o la cadena GS1 legible") String valorCodificado,
        @Schema(description = "SSCC del contenedor, si tiene") String sscc,
        @Schema(description = "lote-gs1 o logistica-gs1; vacio en la etiqueta normal") String plantilla
) {}
