package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.enums.ModoAprobacionAjuste;

import java.math.BigDecimal;

public final class PoliticaAprobacionAjuste {

    private PoliticaAprobacionAjuste() {
    }

    /** Basta superar uno de los umbrales fijados; igualarlo no lo supera. */
    public static boolean requiere(ModoAprobacionAjuste modo, BigDecimal umbralUnidades, BigDecimal umbralValor,
                                   BigDecimal unidades, BigDecimal valor) {
        return switch (modo) {
            case NUNCA -> false;
            case SIEMPRE -> true;
            case SOBRE_UMBRAL -> supera(unidades, umbralUnidades) || supera(valor, umbralValor);
        };
    }

    private static boolean supera(BigDecimal cantidad, BigDecimal umbral) {
        return umbral != null && cantidad.compareTo(umbral) > 0;
    }
}
