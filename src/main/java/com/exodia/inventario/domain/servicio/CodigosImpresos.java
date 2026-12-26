package com.exodia.inventario.domain.servicio;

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
        return BODEGA + codigoBodega;
    }

    public static String lote(Long loteId) {
        return loteId == null ? null : String.format("LOT-%08d", loteId);
    }

    public static Optional<String> codigoDeBodega(String leido) {
        return leido.startsWith(BODEGA) ? Optional.of(leido.substring(BODEGA.length())) : Optional.empty();
    }

    public static Optional<Long> idDeLote(String leido) {
        var coincidencia = LOTE.matcher(leido);
        return coincidencia.matches() ? Optional.of(Long.parseLong(coincidencia.group(1))) : Optional.empty();
    }
}
