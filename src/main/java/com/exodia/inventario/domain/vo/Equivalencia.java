package com.exodia.inventario.domain.vo;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Una unidad de origen son numerador/denominador unidades de destino; se redondea una sola vez, al convertir. */
public record Equivalencia(BigDecimal numerador, BigDecimal denominador) {

    public static final Equivalencia IDENTIDAD = new Equivalencia(BigDecimal.ONE, BigDecimal.ONE);

    public Equivalencia inversa() {
        return new Equivalencia(denominador, numerador);
    }

    /** Encadena esta conversión con la siguiente sin redondear entre medias. */
    public Equivalencia por(Equivalencia siguiente) {
        return new Equivalencia(numerador.multiply(siguiente.numerador),
                denominador.multiply(siguiente.denominador));
    }

    public BigDecimal convertir(BigDecimal cantidad, int escala) {
        return cantidad.multiply(numerador).divide(denominador, escala, RoundingMode.HALF_UP);
    }

    /** Un precio o costo unitario se convierte al revés que una cantidad. */
    public BigDecimal convertirUnitario(BigDecimal unitario, int escala) {
        return inversa().convertir(unitario, escala);
    }

    public BigDecimal factor() {
        BigDecimal factor = numerador.divide(denominador, 12, RoundingMode.HALF_UP).stripTrailingZeros();
        return factor.scale() < 0 ? factor.setScale(0) : factor;
    }
}
