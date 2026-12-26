package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.modelo.extension.ConfigMerma;

import java.math.BigDecimal;

public interface EstrategiaMermaSugerida {

    BigDecimal sugerir(ConfigMerma configuracion, BigDecimal cantidadRecibida);
}
