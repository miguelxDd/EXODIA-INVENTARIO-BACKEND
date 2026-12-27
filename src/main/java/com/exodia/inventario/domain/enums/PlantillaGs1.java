package com.exodia.inventario.domain.enums;

import java.util.Arrays;
import java.util.Optional;

public enum PlantillaGs1 {
    LOTE_GS1("lote-gs1"),
    LOGISTICA_GS1("logistica-gs1");

    private final String parametro;

    PlantillaGs1(String parametro) {
        this.parametro = parametro;
    }

    public String parametro() {
        return parametro;
    }

    public static Optional<PlantillaGs1> de(String parametro) {
        return Arrays.stream(values()).filter(p -> p.parametro.equals(parametro)).findFirst();
    }
}
