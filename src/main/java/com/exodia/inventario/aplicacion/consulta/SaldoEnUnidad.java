package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.repository.projection.ProductoBodegaStockProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.BiConsumer;

/** Los saldos de un producto en unidades distintas nunca se suman sin convertir. */
@Component
@RequiredArgsConstructor
public class SaldoEnUnidad {

    private static final int DECIMALES = 6;

    private final EquivalenciaUnidad equivalencias;

    public BigDecimal sumar(Long empresaId, Long productoId, List<ProductoBodegaStockProjection> saldos,
                            Long unidadDestino, BiConsumer<Long, Long> sinConversion) {
        BigDecimal total = BigDecimal.ZERO;
        for (ProductoBodegaStockProjection saldo : saldos) {
            if (saldo.getUnidadId().equals(unidadDestino)) {
                total = total.add(saldo.getStockCantidad());
                continue;
            }
            var convertido = equivalencias.resolver(empresaId, productoId, saldo.getUnidadId(), unidadDestino)
                    .map(e -> e.convertir(saldo.getStockCantidad(), DECIMALES));
            if (convertido.isPresent()) {
                total = total.add(convertido.get());
            } else {
                sinConversion.accept(saldo.getUnidadId(), unidadDestino);
            }
        }
        return total;
    }
}
