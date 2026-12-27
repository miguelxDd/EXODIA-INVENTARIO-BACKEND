package com.exodia.inventario.domain.vo;

import com.exodia.inventario.domain.enums.TipoOperacionConversion;

import java.math.BigDecimal;

public record ReglaConversion(long id, Long productoId, long unidadOrigenId, BigDecimal factor,
                              TipoOperacionConversion tipo) {

    public Equivalencia equivalencia() {
        return tipo == TipoOperacionConversion.MULTIPLICAR
                ? new Equivalencia(factor, BigDecimal.ONE) : new Equivalencia(BigDecimal.ONE, factor);
    }
}
