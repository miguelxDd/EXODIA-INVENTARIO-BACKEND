package com.exodia.inventario.domain.enums;

import com.exodia.codigos.Simbologia;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SimbologiaEtiqueta {
    CODE_128(Simbologia.CODE_128),
    QR(Simbologia.QR),
    GS1_128(Simbologia.GS1_128),
    ITF_14(Simbologia.ITF_14),
    GS1_DATA_MATRIX(Simbologia.GS1_DATA_MATRIX);

    private final Simbologia biblioteca;

    /** Codifica los datos GS1 del producto en lugar del código interno. */
    public boolean requiereGtin() {
        return this == GS1_128 || this == ITF_14 || this == GS1_DATA_MATRIX;
    }

    public static SimbologiaEtiqueta oPorDefecto(SimbologiaEtiqueta valor) {
        return valor == null ? CODE_128 : valor;
    }
}
