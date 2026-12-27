package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.TipoReferencia;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Filtros de la lista de reservas; todos son opcionales")
public record FiltroReservaRequest(
    @Schema(description = "PENDIENTE, PARCIAL, CUMPLIDA, CANCELADA o EXPIRADA") List<String> estado,
    @Schema(description = "Bodega") Long bodegaId,
    @Schema(description = "Producto") Long productoId,
    @Schema(description = "Tipo del documento que reserva") TipoReferencia tipoReferencia,
    @Schema(description = "ID del documento") Long referenciaId
) {}
