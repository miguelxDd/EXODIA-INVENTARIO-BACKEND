package com.exodia.inventario.domain.servicio;

import java.math.BigDecimal;

public class CalculadorStock {

    public BigDecimal calcularStockDisponible(BigDecimal stockTotal, BigDecimal cantidadReservada) {
        if (stockTotal == null) {
            stockTotal = BigDecimal.ZERO;
        }
        if (cantidadReservada == null) {
            cantidadReservada = BigDecimal.ZERO;
        }
        return stockTotal.subtract(cantidadReservada);
    }

    public boolean hayStockSuficiente(BigDecimal stockDisponible, BigDecimal cantidadSolicitada) {
        if (stockDisponible == null || cantidadSolicitada == null) {
            return false;
        }
        return stockDisponible.compareTo(cantidadSolicitada) >= 0;
    }

    public BigDecimal aplicarSigno(BigDecimal cantidad, int signo) {
        if (cantidad == null) {
            throw new IllegalArgumentException("La cantidad no puede ser nula");
        }
        if (signo == 0) {
            return BigDecimal.ZERO;
        }
        return signo < 0 ? cantidad.negate() : cantidad;
    }
}
