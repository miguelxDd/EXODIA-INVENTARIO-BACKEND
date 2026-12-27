package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Saldo calculado del kardex en la unidad de cada regla de máximo y mínimo. */
@Component
@RequiredArgsConstructor
public class SaldoMaximoMinimo {

    private final StockQueryService stock;

    public Saldos de(Long empresaId, Long bodegaId, Long productoId) {
        Map<List<Long>, BigDecimal> saldos = new HashMap<>();
        stock.obtenerStockPorProductoBodega(empresaId, bodegaId, productoId).forEach(f ->
                saldos.put(List.of(f.getProductoId(), f.getBodegaId(), f.getUnidadId()), f.getStockCantidad()));
        return regla -> saldos.getOrDefault(
                List.of(regla.getProductoId(), regla.getBodega().getId(), regla.getUnidad().getId()), BigDecimal.ZERO);
    }

    @FunctionalInterface
    public interface Saldos {
        BigDecimal de(MaximoMinimo regla);
    }
}
