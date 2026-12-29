package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Reserva del stock de las lineas de una venta confirmada")
public record ReservarVentaRequest(
    @Schema(description = "ID de la venta") @NotNull Long ventaId,
    @Schema(description = "Bodega de despacho") @NotNull @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @Schema(description = "Hasta cuando se aparta; por defecto, las horas configuradas por la empresa")
    OffsetDateTime vigenteHasta,
    @NotEmpty @Size(max = 500) List<@Valid Linea> lineas
) {
    public record Linea(
        @Schema(description = "ID de la linea de la venta") @NotNull Long referenciaLineaId,
        @NotNull Long productoId,
        @NotNull Long unidadId,
        @NotNull @Positive BigDecimal cantidad,
        @Schema(description = "Contenedor concreto; manda sobre el lote y la politica") @EnAlcance(RecursoBodega.CONTENEDOR) Long contenedorId,
        @Schema(description = "Lote concreto a apartar") Long loteId,
        @Schema(description = "Numero de lote a apartar, alternativa a loteId") @Size(max = 100) String numeroLote
    ) {
        public Linea(Long referenciaLineaId, Long productoId, Long unidadId, BigDecimal cantidad) {
            this(referenciaLineaId, productoId, unidadId, cantidad, null, null, null);
        }
    }
}
