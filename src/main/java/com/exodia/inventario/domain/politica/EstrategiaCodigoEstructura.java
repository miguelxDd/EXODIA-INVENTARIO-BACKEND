package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.enums.TipoNodo;

public interface EstrategiaCodigoEstructura {

    String prefijo(TipoNodo tipo);

    /** Convierte un valor libre (por ejemplo el texto de una ubicación) en el segmento del nodo; falla si no queda nada válido. */
    String segmento(TipoNodo tipo, String valor);

    /** Operación inversa de {@link #segmento}: el valor corto que se guarda en las columnas de texto de la ubicación. */
    String valor(TipoNodo tipo, String segmento);

    String segmentoNumerado(TipoNodo tipo, String prefijo, long numero, int digitos);

    String codigoCompleto(String codigoPadre, String segmento);

    String codigoBarras(String codigoBodega, String codigoCompleto);
}
