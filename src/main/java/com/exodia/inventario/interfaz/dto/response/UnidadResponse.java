package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Datos de una unidad de medida")
public record UnidadResponse(
    @Schema(description = "ID de la unidad") Long id,
    @Schema(description = "Codigo de la unidad") String codigo,
    @Schema(description = "Nombre de la unidad") String nombre,
    @Schema(description = "Abreviatura") String abreviatura,
    @Schema(description = "CONTEO, MASA, VOLUMEN, LONGITUD, AREA u OTRA") String magnitud,
    @Schema(description = "Unidades de referencia en una de esta") BigDecimal factorReferencia,
    @Schema(description = "Decimales que admite") Integer decimales,
    @Schema(description = "Activa") Boolean activo,
    @Schema(description = "Código de unidad de Hacienda; nulo si Catálogo no lo ha enviado") Integer codigoMh
) {}
