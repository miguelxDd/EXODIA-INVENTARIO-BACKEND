package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.domain.enums.TipoNodo;

public class EstrategiaCodigoPorDefecto implements EstrategiaCodigoEstructura {

    private static final String SEPARADOR = "-";
    static final int MAX_SEGMENTO = 20;

    @Override
    public String prefijo(TipoNodo tipo) {
        return switch (tipo) {
            case ZONA -> "Z";
            case PASILLO -> "P";
            case ESTANTE -> "E";
            case NIVEL -> "N";
        };
    }

    @Override
    public String segmento(TipoNodo tipo, String valor) {
        String limpio = normalizar(valor);
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("El segmento solo admite letras y numeros");
        }
        String prefijo = prefijo(tipo);
        String segmento = limpio.length() > prefijo.length() && limpio.startsWith(prefijo) ? limpio : prefijo + limpio;
        return validarLongitud(segmento);
    }

    @Override
    public String valor(TipoNodo tipo, String segmento) {
        String prefijo = prefijo(tipo);
        return segmento.length() > prefijo.length() && segmento.startsWith(prefijo)
                ? segmento.substring(prefijo.length()) : segmento;
    }

    @Override
    public String segmentoNumerado(TipoNodo tipo, String prefijo, long numero, int digitos) {
        String base = prefijo == null || prefijo.isBlank() ? prefijo(tipo) : normalizar(prefijo);
        String relleno = String.format("%0" + Math.max(digitos, 1) + "d", numero);
        return validarLongitud(base + relleno);
    }

    @Override
    public String codigoCompleto(String codigoPadre, String segmento) {
        return codigoPadre == null ? segmento : codigoPadre + SEPARADOR + segmento;
    }

    @Override
    public String codigoBarras(String codigoBodega, String codigoCompleto) {
        return CodigosImpresos.enBodega(codigoBodega, codigoCompleto);
    }

    private String normalizar(String valor) {
        return valor == null ? "" : valor.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    private String validarLongitud(String segmento) {
        if (segmento.length() > MAX_SEGMENTO) {
            throw new IllegalArgumentException("El segmento no puede superar " + MAX_SEGMENTO + " caracteres");
        }
        return segmento;
    }
}
