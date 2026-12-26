package com.exodia.inventario.domain.vo;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Saldo valorizado de un producto en su unidad base. */
public record SaldoCosto(long empresaId, long productoId, BigDecimal cantidad, BigDecimal importe,
                         BigDecimal ultimoCosto) {

    public static final int ESCALA = 10;

    public BigDecimal costoVigente() {
        return cantidad.signum() > 0 ? importe.divide(cantidad, ESCALA, RoundingMode.HALF_UP) : ultimoCosto;
    }

    public SaldoCosto con(BigDecimal nuevaCantidad, BigDecimal nuevoImporte) {
        BigDecimal costo = nuevaCantidad.signum() > 0
                ? nuevoImporte.divide(nuevaCantidad, ESCALA, RoundingMode.HALF_UP) : costoVigente();
        return new SaldoCosto(empresaId, productoId, nuevaCantidad, nuevoImporte, costo);
    }
}
