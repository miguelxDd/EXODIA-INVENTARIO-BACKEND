package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.consulta.SaldoEnUnidad;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import com.exodia.inventario.repository.projection.ProductoBodegaStockProjection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Saldo calculado del kardex en la unidad de cada regla de máximo y mínimo. */
@Component
@RequiredArgsConstructor
@Slf4j
public class SaldoMaximoMinimo {

    private final StockQueryService stock;
    private final SaldoEnUnidad enUnidad;

    public Saldos de(Long empresaId, Long bodegaId, Long productoId) {
        Map<List<Long>, List<ProductoBodegaStockProjection>> saldos = stock
                .obtenerStockPorProductoBodega(empresaId, bodegaId, productoId).stream()
                .collect(Collectors.groupingBy(f -> List.of(f.getProductoId(), f.getBodegaId())));
        return regla -> enUnidad.sumar(empresaId, regla.getProductoId(),
                saldos.getOrDefault(List.of(regla.getProductoId(), regla.getBodega().getId()), List.of()),
                regla.getUnidad().getId(), (origen, destino) ->
                        log.warn("Sin conversion de la unidad {} a la {}: el saldo del producto {} no la incluye",
                                origen, destino, regla.getProductoId()));
    }

    @FunctionalInterface
    public interface Saldos {
        BigDecimal de(MaximoMinimo regla);
    }
}
