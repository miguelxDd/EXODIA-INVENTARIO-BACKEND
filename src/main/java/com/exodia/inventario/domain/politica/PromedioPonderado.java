package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.enums.MetodoCosto;
import com.exodia.inventario.domain.vo.SaldoCosto;
import com.exodia.inventario.exception.OperacionInvalidaException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class PromedioPonderado implements MetodoValuacion {

    private static final BigDecimal RESIDUO = new BigDecimal("0.000001");

    @Override
    public MetodoCosto metodo() {
        return MetodoCosto.PROMEDIO_PONDERADO;
    }

    @Override
    public Valuacion entrada(SaldoCosto saldo, BigDecimal cantidad, BigDecimal importe) {
        return new Valuacion(importe, saldo.con(saldo.cantidad().add(cantidad), saldo.importe().add(importe)));
    }

    @Override
    public Valuacion salida(SaldoCosto saldo, BigDecimal cantidad) {
        // La última salida se lleva todo el importe para que no queden céntimos sin unidades.
        if (cantidad.compareTo(saldo.cantidad().subtract(RESIDUO)) >= 0) {
            return new Valuacion(saldo.importe().negate(), saldo.con(BigDecimal.ZERO, BigDecimal.ZERO));
        }
        BigDecimal importe = cantidad.multiply(saldo.costoVigente()).setScale(SaldoCosto.ESCALA, RoundingMode.HALF_UP);
        return new Valuacion(importe.negate(),
                saldo.con(saldo.cantidad().subtract(cantidad), saldo.importe().subtract(importe)));
    }

    @Override
    public Valuacion revalorizacion(SaldoCosto saldo, BigDecimal importe) {
        BigDecimal nuevo = saldo.importe().add(importe);
        if (nuevo.signum() < 0) {
            throw new OperacionInvalidaException("El ajuste de precio deja el inventario con valor negativo");
        }
        return new Valuacion(importe, saldo.con(saldo.cantidad(), nuevo));
    }
}
