package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.TipoReferencia;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Filtros de la lista de reservas; todos son opcionales")
public record FiltroReservaRequest(
    @Schema(description = "PENDIENTE, PARCIAL, CUMPLIDA, CANCELADA o EXPIRADA") List<String> estado,
    @Schema(description = "Bodega") @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @Schema(description = "Producto") Long productoId,
    @Schema(description = "Tipo del documento que reserva") TipoReferencia tipoReferencia,
    @Schema(description = "ID del documento") Long referenciaId
) {}
