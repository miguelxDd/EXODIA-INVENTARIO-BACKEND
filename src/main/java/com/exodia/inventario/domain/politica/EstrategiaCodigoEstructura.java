package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.enums.TipoNodo;

public interface EstrategiaCodigoEstructura {

    String prefijo(TipoNodo tipo);

    String segmento(TipoNodo tipo, String valor);

    String valor(TipoNodo tipo, String segmento);

    String segmentoNumerado(TipoNodo tipo, String prefijo, long numero, int digitos);

    String codigoCompleto(String codigoPadre, String segmento);

    String codigoBarras(String codigoBodega, String codigoCompleto);
}
