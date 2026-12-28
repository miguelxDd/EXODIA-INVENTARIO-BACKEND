package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.repository.costeo.LibroCostoRepository.Asiento;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * El auxiliar a costo promedio: cantidades en unidad base y saldo valorizado al promedio vigente en la empresa,
 * igual que la valorización. Se alimenta en el orden del kardex.
 */
public class ValorizacionAuxiliar {

    public record Paso(BigDecimal cantidadBase, BigDecimal costoPromedio, BigDecimal valorPromedio,
                       BigDecimal saldoCantidadBase, BigDecimal saldoValorPromedio) {}

    private final Map<Long, Asiento> porOperacion = new HashMap<>();
    private final Long unidadBaseId;
    private BigDecimal saldo = BigDecimal.ZERO;
    private BigDecimal promedio = BigDecimal.ZERO;

    public ValorizacionAuxiliar(List<Asiento> libro, Long bodegaId, OffsetDateTime desde) {
        this.unidadBaseId = libro.isEmpty() ? null : libro.getLast().unidadId();
        for (Asiento a : libro) {
            porOperacion.put(a.operacionId(), a);
            if (desde != null && a.fecha().isBefore(desde)) {
                if (bodegaId == null || bodegaId == a.bodegaId()) saldo = saldo.add(a.cantidad());
                if (!a.interno()) promedio = a.promedio();
            }
        }
    }

    public Long unidadBaseId() {
        return unidadBaseId;
    }

    public BigDecimal saldoCantidad() {
        return saldo.stripTrailingZeros();
    }

    public BigDecimal saldoValor() {
        return saldo.multiply(promedio).setScale(10, RoundingMode.HALF_UP).stripTrailingZeros();
    }

    public Paso avanzar(long operacionId) {
        Asiento a = porOperacion.get(operacionId);
        if (a == null) {
            return new Paso(null, null, null, saldoCantidad(), saldoValor());
        }
        saldo = saldo.add(a.cantidad());
        if (!a.interno()) promedio = a.promedio();
        return new Paso(a.cantidad().stripTrailingZeros(), a.costoUnitario().stripTrailingZeros(),
                a.importe().stripTrailingZeros(), saldoCantidad(), saldoValor());
    }
}
