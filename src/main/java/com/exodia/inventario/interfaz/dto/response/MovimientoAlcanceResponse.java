package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record MovimientoAlcanceResponse(Long operacionId, OffsetDateTime fecha, String tipo, BigDecimal cantidad,
                                        Long contenedorId, String codigoBarras, Long productoId, String numeroLote,
                                        Long ubicacionId, String referenciaTipo, Long referenciaId,
                                        Long referenciaLineaId,
    Long creadoPor
) {
}
