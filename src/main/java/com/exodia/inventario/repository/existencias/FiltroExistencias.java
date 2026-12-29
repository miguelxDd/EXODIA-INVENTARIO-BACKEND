package com.exodia.inventario.repository.existencias;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Condiciones SQL de un alcance; todas usan el parámetro {@code :alcanceId}. Los alias son
 * {@code c} (contenedor), {@code o} (operación) y {@code t} (transferencia).
 */
public record FiltroExistencias(Long alcanceId, String contenedores, String movimientos, String transito) {

    /** Los ids vienen de la base, nunca del cliente. Lo en tránsito se ve desde el origen o el destino. */
    public FiltroExistencias acotado(Set<Long> bodegas) {
        if (bodegas.isEmpty()) return this;
        String ids = bodegas.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
        return new FiltroExistencias(alcanceId,
                "(" + contenedores + ") AND c.bodega_id IN (" + ids + ")",
                "(" + movimientos + ") AND o.bodega_id IN (" + ids + ")",
                transito == null ? null : "(" + transito + ") AND (t.bodega_origen_id IN (" + ids
                        + ") OR t.bodega_destino_id IN (" + ids + "))");
    }
}
