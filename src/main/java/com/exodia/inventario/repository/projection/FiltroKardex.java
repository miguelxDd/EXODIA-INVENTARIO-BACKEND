package com.exodia.inventario.repository.projection;

import java.time.OffsetDateTime;
import java.util.List;

public record FiltroKardex(Long contenedorId, String codigoBarras, List<Long> productoIds, List<Long> bodegaIds,
                           Long ubicacionId, Long proveedorId, String numeroLote, List<String> tipos,
                           OffsetDateTime desde, OffsetDateTime hasta) {
}
