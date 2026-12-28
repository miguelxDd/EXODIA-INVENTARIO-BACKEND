package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record MovimientoExistencia(long operacionId, OffsetDateTime fecha, String tipo, BigDecimal cantidad,
                                   long contenedorId, String codigoBarras, long productoId, String numeroLote,
                                   long ubicacionId, String referenciaTipo, Long referenciaId,
                                   Long referenciaLineaId, long filas, Long creadoPor) {
}
