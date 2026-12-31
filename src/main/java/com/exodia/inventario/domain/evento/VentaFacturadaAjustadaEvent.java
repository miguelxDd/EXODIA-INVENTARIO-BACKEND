package com.exodia.inventario.domain.evento;

import java.time.OffsetDateTime;
import java.util.List;

public record VentaFacturadaAjustadaEvent(
        Long ajusteId,
        Long empresaId,
        Long bodegaId,
        Long ventaId,
        int lineasProcesadas,
        List<Long> productoIds,
        List<Long> contenedorIds,
        OffsetDateTime timestamp
) {
    public VentaFacturadaAjustadaEvent(Long ajusteId,
                                       Long empresaId,
                                       Long bodegaId,
                                       Long ventaId,
                                       int lineasProcesadas,
                                       List<Long> productoIds,
                                       List<Long> contenedorIds) {
        this(ajusteId, empresaId, bodegaId, ventaId, lineasProcesadas,
                productoIds,
                contenedorIds, OffsetDateTime.now());
    }
}
