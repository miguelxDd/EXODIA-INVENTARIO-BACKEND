package com.exodia.inventario.domain.enums;

import java.util.List;

/** Cada propósito admite las zonas y tipos listados, en orden de preferencia para elegir solo. */
public enum UbicacionPorDefecto {
    RECIBO(TipoZona.RECIBO, TipoUbicacion.RECEPCION),
    MERMA(TipoZona.MERMA, null),
    DESPACHO(TipoZona.DESPACHO, null),
    CUARENTENA(TipoZona.CUARENTENA, null);

    private final TipoZona zona;
    private final TipoUbicacion tipo;

    UbicacionPorDefecto(TipoZona zona, TipoUbicacion tipo) {
        this.zona = zona;
        this.tipo = tipo;
    }

    public TipoZona zona() {
        return zona;
    }

    public List<TipoUbicacion> tipos() {
        return tipo == null ? List.of() : List.of(tipo);
    }
}
