package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Mover varios contenedores: indica exactamente uno de contenedorIds, loteId o recepcionId")
public record MoverEnBloqueRequest(
        @NotNull @Schema(description = "Ubicacion destino") @EnAlcance(RecursoBodega.UBICACION) Long ubicacionDestinoId,
        @Schema(description = "Contenedores a mover") @EnAlcance(RecursoBodega.CONTENEDOR) List<@NotNull Long> contenedorIds,
        @Schema(description = "Todo el lote que hay en la bodega del destino") @EnAlcance(RecursoBodega.LOTE) Long loteId,
        @Schema(description = "Todo lo que entro en una recepcion y sigue en la bodega del destino") @EnAlcance(RecursoBodega.RECEPCION) Long recepcionId,
        @Size(max = 500) @Schema(description = "Comentarios") String comentarios
) {}
