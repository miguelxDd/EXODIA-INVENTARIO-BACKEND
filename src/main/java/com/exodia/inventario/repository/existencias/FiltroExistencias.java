package com.exodia.inventario.repository.existencias;

/**
 * Condiciones SQL de un alcance; todas usan el parámetro {@code :alcanceId}. Los alias son
 * {@code c} (contenedor), {@code o} (operación) y {@code t} (transferencia).
 */
public record FiltroExistencias(Long alcanceId, String contenedores, String movimientos, String transito) {
}
