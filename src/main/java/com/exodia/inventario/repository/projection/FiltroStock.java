package com.exodia.inventario.repository.projection;

import java.util.Set;

public record FiltroStock(Set<Long> bodegaIds, Set<Long> productoIds, Long proveedorId, Long ubicacionId,
                          String codigoBarras, String numeroLote) {
}
