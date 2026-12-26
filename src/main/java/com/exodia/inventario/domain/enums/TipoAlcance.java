package com.exodia.inventario.domain.enums;

import java.util.Arrays;
import java.util.Optional;

public enum TipoAlcance {
    BODEGA,
    ZONA,
    PASILLO,
    ESTANTE,
    NIVEL,
    UBICACION,
    CONTENEDOR,
    LOTE,
    PRODUCTO;

    public static Optional<TipoAlcance> de(TipoLectura lectura) {
        return Arrays.stream(values()).filter(t -> t.name().equals(lectura.name())).findFirst();
    }
}
