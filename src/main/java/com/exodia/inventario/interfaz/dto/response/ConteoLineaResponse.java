package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Linea de un conteo fisico")
public record ConteoLineaResponse(
    @Schema(description = "ID") Long id,
    @Schema(description = "ID del contenedor") Long contenedorId,
    @Schema(description = "Cantidad en sistema") BigDecimal cantidadSistema,
    @Schema(description = "Cantidad contada") BigDecimal cantidadContada,
    @Schema(description = "Diferencia") BigDecimal diferencia,
    @Schema(description = "Fue aplicado") Boolean aplicado,
    @Schema(description = "Codigo del contenedor") String codigoBarras,
    @Schema(description = "ID del producto") Long productoId,
    @Schema(description = "Numero de lote") String numeroLote,
    @Schema(description = "Ubicacion donde esta") Long ubicacionId,
    @Schema(description = "Unidad en que se conto") Long unidadId,
    @Schema(description = "Usuario de Accesos que conto la linea") Long contadoPor,
    @Schema(description = "La conto quien consulta, que por tanto no puede aprobar") boolean contadoPorMi
) {
    public ConteoLineaResponse sinEsperado() {
        return new ConteoLineaResponse(id, contenedorId, null, cantidadContada, null, aplicado, codigoBarras,
                productoId, numeroLote, ubicacionId, unidadId, contadoPor, contadoPorMi);
    }
}
