package com.exodia.inventario.aplicacion.consulta;

import java.util.Set;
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
                       BigDecimal saldoCantidadBase, BigDecimal saldoValorPromedio, Long unidadBaseId) {}

    private final Map<Long, Asiento> porOperacion = new HashMap<>();
    private final Map<Long, BigDecimal> promedioTras = new HashMap<>();
    private final Long unidadBaseId;
    private final BigDecimal promedioFinal;
    private BigDecimal saldo = BigDecimal.ZERO;
    private BigDecimal promedio = BigDecimal.ZERO;

    public ValorizacionAuxiliar(List<Asiento> libro, Set<Long> bodegas, OffsetDateTime desde, OffsetDateTime hasta) {
        this.unidadBaseId = libro.isEmpty() ? null : libro.getLast().unidadId();
        BigDecimal vigente = BigDecimal.ZERO;
        BigDecimal alCierre = BigDecimal.ZERO;
        for (Asiento a : libro) {
            porOperacion.put(a.operacionId(), a);
            if (!a.interno()) vigente = a.promedio();
            promedioTras.put(a.operacionId(), vigente);
            if (hasta == null || !a.fecha().isAfter(hasta)) alCierre = vigente;
            if (desde != null && a.fecha().isBefore(desde)) {
                if (bodegas.isEmpty() || bodegas.contains(a.bodegaId())) saldo = saldo.add(a.cantidad());
                promedio = vigente;
            }
        }
        this.promedioFinal = alCierre;
    }

    public Long unidadBaseId() {
        return unidadBaseId;
    }

    public BigDecimal saldoCantidad() {
        return saldo.stripTrailingZeros();
    }

    public BigDecimal saldoValor() {
        return valorar(promedio);
    }

    /** El saldo al cierre, al promedio que rige entonces aunque lo haya movido otra bodega. */
    public BigDecimal saldoFinalValor() {
        return valorar(promedioFinal);
    }

    private BigDecimal valorar(BigDecimal costo) {
        return saldo.multiply(costo).setScale(10, RoundingMode.HALF_UP).stripTrailingZeros();
    }

    public Paso avanzar(long operacionId) {
        Asiento a = porOperacion.get(operacionId);
        if (a == null) {
            return new Paso(null, null, null, saldoCantidad(), saldoValor(), unidadBaseId);
        }
        saldo = saldo.add(a.cantidad());
        promedio = promedioTras.get(operacionId);
        return new Paso(a.cantidad().stripTrailingZeros(), a.costoUnitario().stripTrailingZeros(),
                a.importe().stripTrailingZeros(), saldoCantidad(), saldoValor(), a.unidadId());
    }
}
