package com.exodia.inventario.domain.evento;

import java.time.OffsetDateTime;
import java.util.List;

public record InventarioRecibidoEvent(
        Long recepcionId,
        Long empresaId,
        Long bodegaId,
        List<Long> contenedorIds,
        List<Long> productoIds,
        int totalLineas,
        OffsetDateTime timestamp
) {
    public InventarioRecibidoEvent(Long recepcionId, Long empresaId, Long bodegaId,
                                   List<Long> contenedorIds,
                                   List<Long> productoIds,
                                   int totalLineas) {
        this(recepcionId, empresaId, bodegaId, contenedorIds, productoIds,
                totalLineas, OffsetDateTime.now());
    }
}
