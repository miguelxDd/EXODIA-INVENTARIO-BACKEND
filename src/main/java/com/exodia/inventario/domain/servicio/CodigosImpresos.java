package com.exodia.inventario.domain.servicio;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * El código de bodega es único por empresa y el id del lote no se repite entre productos,
 * así que ambos códigos se derivan sin guardar nada.
 */
public final class CodigosImpresos {

    private static final String BODEGA = "BOD-";
    private static final Pattern LOTE = Pattern.compile("LOT-(\\d{1,18})");

    private CodigosImpresos() {
    }

    public static String bodega(String codigoBodega) {
        return codigoBodega.startsWith(BODEGA) ? codigoBodega : BODEGA + codigoBodega;
    }

    public static String enBodega(String codigoBodega, String codigo) {
        String prefijo = codigoBodega + "-";
        return codigo.startsWith(prefijo) ? codigo : prefijo + codigo;
    }

    public static String lote(Long loteId) {
        return loteId == null ? null : String.format("LOT-%08d", loteId);
    }

    /** Primero sin prefijo: así siguen leyéndose las etiquetas impresas como BOD-BOD-… */
    public static List<String> codigosDeBodega(String leido) {
        return leido.startsWith(BODEGA) ? List.of(leido.substring(BODEGA.length()), leido) : List.of();
    }

    public static Optional<Long> idDeLote(String leido) {
        var coincidencia = LOTE.matcher(leido);
        return coincidencia.matches() ? Optional.of(Long.parseLong(coincidencia.group(1))) : Optional.empty();
    }
}
