package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.domain.enums.TipoOperacionConversion;
import com.exodia.inventario.domain.modelo.catalogo.ConversionUnidad;
import com.exodia.inventario.repository.catalogo.ConversionUnidadRepository;
import com.exodia.inventario.repository.projection.ProductoBodegaStockProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

/** Los saldos de un producto en unidades distintas nunca se suman sin convertir. */
@Component
@RequiredArgsConstructor
public class SaldoEnUnidad {

    private static final int DECIMALES = 6;

    private final ConversionUnidadRepository conversiones;

    public BigDecimal sumar(Long empresaId, Long productoId, List<ProductoBodegaStockProjection> saldos,
                            Long unidadDestino, BiConsumer<Long, Long> sinConversion) {
        BigDecimal total = BigDecimal.ZERO;
        for (ProductoBodegaStockProjection saldo : saldos) {
            if (saldo.getUnidadId().equals(unidadDestino)) {
                total = total.add(saldo.getStockCantidad());
                continue;
            }
            var convertido = convertir(empresaId, productoId, saldo.getStockCantidad(),
                    saldo.getUnidadId(), unidadDestino);
            if (convertido.isPresent()) {
                total = total.add(convertido.get());
            } else {
                sinConversion.accept(saldo.getUnidadId(), unidadDestino);
            }
        }
        return total;
    }

    private Optional<BigDecimal> convertir(Long empresaId, Long productoId, BigDecimal cantidad,
                                           Long origen, Long destino) {
        return buscar(empresaId, productoId, origen, destino)
                .map(c -> c.convertir(cantidad))
                .or(() -> buscar(empresaId, productoId, destino, origen).map(c -> invertir(c, cantidad)));
    }

    private Optional<ConversionUnidad> buscar(Long empresaId, Long productoId, Long origen, Long destino) {
        return conversiones.findByEmpresaIdAndUnidadOrigenIdAndUnidadDestinoIdAndProductoId(
                        empresaId, origen, destino, productoId)
                .or(() -> conversiones.findByEmpresaIdAndUnidadOrigenIdAndUnidadDestinoIdAndProductoIdIsNull(
                        empresaId, origen, destino))
                .filter(ConversionUnidad::getActivo);
    }

    private BigDecimal invertir(ConversionUnidad conversion, BigDecimal cantidad) {
        return conversion.getTipoOperacion() == TipoOperacionConversion.MULTIPLICAR
                ? cantidad.divide(conversion.getFactorConversion(), DECIMALES, RoundingMode.HALF_UP)
                : cantidad.multiply(conversion.getFactorConversion());
    }
}
