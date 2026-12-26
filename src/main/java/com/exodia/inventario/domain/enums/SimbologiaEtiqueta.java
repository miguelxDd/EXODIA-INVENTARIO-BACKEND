package com.exodia.inventario.domain.enums;

import com.exodia.codigos.Simbologia;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SimbologiaEtiqueta {
    CODE_128(Simbologia.CODE_128),
    QR(Simbologia.QR);

    private final Simbologia biblioteca;

    public static SimbologiaEtiqueta oPorDefecto(SimbologiaEtiqueta valor) {
        return valor == null ? CODE_128 : valor;
    }
}
