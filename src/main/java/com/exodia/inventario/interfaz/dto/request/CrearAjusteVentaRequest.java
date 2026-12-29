package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Peticion para ajustar inventario por venta facturada")
public record CrearAjusteVentaRequest(
    @Schema(description = "ID de la bodega origen") @NotNull @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @Schema(description = "ID de la venta/factura origen") @NotNull @jakarta.validation.constraints.Positive Long ventaId,
    @Schema(description = "Comentarios del ajuste") @Size(max = 2000) String comentarios,
    @Schema(description = "Lineas del ajuste") @NotEmpty @Valid List<@NotNull AjusteVentaLineaRequest> lineas,
    @Valid @Schema(description = "Documento de respaldo (DTE de la venta)") DocumentoRequest documento,
    @Schema(description = "Cliente de la venta") Long terceroId
) {
    public CrearAjusteVentaRequest(Long bodegaId, Long ventaId, String comentarios,
                                   List<AjusteVentaLineaRequest> lineas) {
        this(bodegaId, ventaId, comentarios, lineas, null, null);
    }
}
