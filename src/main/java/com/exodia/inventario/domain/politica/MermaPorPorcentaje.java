package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.modelo.extension.ConfigMerma;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class MermaPorPorcentaje implements EstrategiaMermaSugerida {

    @Override
    public BigDecimal sugerir(ConfigMerma configuracion, BigDecimal cantidadRecibida) {
        if (configuracion == null || configuracion.getPorcentajeMerma() == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal sugerida = cantidadRecibida.multiply(configuracion.getPorcentajeMerma())
                .divide(BigDecimal.valueOf(100), 6, RoundingMode.DOWN);
        BigDecimal tope = configuracion.getCantidadFijaMerma();
        return tope == null ? sugerida : sugerida.min(tope);
    }
}
