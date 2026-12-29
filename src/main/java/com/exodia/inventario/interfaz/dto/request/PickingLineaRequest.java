package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@Schema(description = "Linea de una orden de picking")
public record PickingLineaRequest(
    @Schema(description = "ID del producto") @NotNull Long productoId,
    @Schema(description = "ID de la unidad") @NotNull Long unidadId,
    @Schema(description = "Cantidad solicitada") @NotNull @Positive BigDecimal cantidadSolicitada,
    @Schema(description = "ID del contenedor (requerido cuando politicaSalida = MANUAL)") @EnAlcance(RecursoBodega.CONTENEDOR) Long contenedorId
) {}
