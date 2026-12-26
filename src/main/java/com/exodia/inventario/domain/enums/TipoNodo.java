package com.exodia.inventario.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TipoNodo {
    ZONA("Zona", TipoLectura.ZONA),
    PASILLO("Pasillo", TipoLectura.PASILLO),
    ESTANTE("Estante", TipoLectura.ESTANTE),
    NIVEL("Nivel", TipoLectura.NIVEL);

    private final String etiqueta;
    private final TipoLectura lectura;
}
