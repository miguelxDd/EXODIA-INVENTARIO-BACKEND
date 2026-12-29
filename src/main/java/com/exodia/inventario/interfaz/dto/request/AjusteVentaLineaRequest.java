package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Linea de ajuste por venta facturada")
public record AjusteVentaLineaRequest(
    @Schema(description = "ID del producto") @NotNull Long productoId,
    @Schema(description = "ID de la unidad") @NotNull Long unidadId,
    @Schema(description = "Cantidad a descontar") @NotNull @Positive BigDecimal cantidad,
    @Schema(description = "Contenedor concreto; manda sobre el lote y la politica") @EnAlcance(RecursoBodega.CONTENEDOR) Long contenedorId,
    @Schema(description = "ID de la linea de venta/factura origen") Long referenciaLineaId,
    @Schema(description = "Lote concreto a descontar") Long loteId,
    @Schema(description = "Numero de lote a descontar, alternativa a loteId") @Size(max = 100) String numeroLote
) {
    public AjusteVentaLineaRequest(Long productoId, Long unidadId, BigDecimal cantidad, Long contenedorId,
                                   Long referenciaLineaId) {
        this(productoId, unidadId, cantidad, contenedorId, referenciaLineaId, null, null);
    }
}
