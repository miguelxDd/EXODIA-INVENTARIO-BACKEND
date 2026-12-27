package com.exodia.inventario.domain.vo;

/** {@code referencia} es lo que la persona reconoce: número de documento, código de barras o unidad. */
public record BloqueoCambio(String codigo, String referencia, String mensaje) {
}
