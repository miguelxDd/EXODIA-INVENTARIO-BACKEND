package com.exodia.inventario.infraestructura.etiqueta;

import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;

/** Cómo se dibuja un código en ZPL para una simbología. */
public interface BloqueZpl {

    SimbologiaEtiqueta simbologia();

    /** Alto en puntos que ocupa el bloque, con su texto legible si lo lleva. */
    int alto();

    String bloque(int x, int y, String codigoEscapado);
}
