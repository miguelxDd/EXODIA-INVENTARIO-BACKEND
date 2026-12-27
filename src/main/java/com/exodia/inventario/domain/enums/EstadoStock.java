package com.exodia.inventario.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EstadoStock {
    DEBAJO("DEBAJO"),
    EN_RANGO("EN_RANGO"),
    ARRIBA("ARRIBA");

    private final String codigo;

    public static EstadoStock de(BigDecimal stock, BigDecimal minimo, BigDecimal maximo) {
        if (stock.compareTo(minimo) < 0) {
            return DEBAJO;
        }
        return stock.compareTo(maximo) > 0 ? ARRIBA : EN_RANGO;
    }
}
