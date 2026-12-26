package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.enums.MetodoCosto;
import com.exodia.inventario.domain.vo.SaldoCosto;

import java.math.BigDecimal;

/** Método del art. 143 del Código Tributario. Las cantidades van en la unidad base y en positivo. */
public interface MetodoValuacion {

    MetodoCosto metodo();

    Valuacion entrada(SaldoCosto saldo, BigDecimal cantidad, BigDecimal importe);

    Valuacion salida(SaldoCosto saldo, BigDecimal cantidad);

    Valuacion revalorizacion(SaldoCosto saldo, BigDecimal importe);

    /** Importe con signo que mueve la operación y saldo que deja. */
    record Valuacion(BigDecimal importe, SaldoCosto saldo) {}
}
