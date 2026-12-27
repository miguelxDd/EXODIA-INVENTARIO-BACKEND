package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Reparto de una merma por producto")
public record MermaPorProductoResponse(
    @Schema(description = "true si no se desconto nada") boolean simulado,
    @Schema(description = "ID del producto") Long productoId,
    @Schema(description = "ID de la bodega") Long bodegaId,
    @Schema(description = "ID de la unidad") Long unidadId,
    @Schema(description = "Cantidad total") BigDecimal cantidad,
    @Schema(description = "Reparto en orden de salida") List<Asignacion> asignaciones
) {
    @Schema(name = "MermaAsignacion")
    public record Asignacion(
        @Schema(description = "ID del contenedor") Long contenedorId,
        @Schema(description = "Codigo de barras") String codigoBarras,
        @Schema(description = "Disponible antes de la merma") BigDecimal disponible,
        @Schema(description = "Cantidad descontada de este contenedor") BigDecimal cantidad,
        @Schema(description = "ID del registro de merma; nulo al simular") Long mermaId
    ) {}
}
