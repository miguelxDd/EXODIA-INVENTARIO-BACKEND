package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.MotivoMermaCodigo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@Schema(description = "Merma de un producto repartida entre sus contenedores segun la politica de salida")
public record CrearMermaPorProductoRequest(
    @Schema(description = "ID del producto") @NotNull Long productoId,
    @Schema(description = "ID de la bodega") @NotNull @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @Schema(description = "ID de la unidad") @NotNull Long unidadId,
    @Schema(description = "Cantidad total de merma") @NotNull @Positive BigDecimal cantidad,
    @Schema(description = "Motivo estructurado") MotivoMermaCodigo motivoCodigo,
    @Schema(description = "Comentarios") String comentarios,
    @Schema(description = "Si es true devuelve el reparto sin descontar ni exigir Idempotency-Key") Boolean simular,
    @Schema(description = "Solo este lote") @EnAlcance(RecursoBodega.LOTE) Long loteId,
    @Schema(description = "Solo este numero de lote") String numeroLote,
    @Schema(description = "Solo lo que esta en esta ubicacion") @EnAlcance(RecursoBodega.UBICACION) Long ubicacionId
) {
    public CrearMermaPorProductoRequest(Long productoId, Long bodegaId, Long unidadId, java.math.BigDecimal cantidad,
                                        MotivoMermaCodigo motivoCodigo, String comentarios, Boolean simular) {
        this(productoId, bodegaId, unidadId, cantidad, motivoCodigo, comentarios, simular, null, null, null);
    }
}
