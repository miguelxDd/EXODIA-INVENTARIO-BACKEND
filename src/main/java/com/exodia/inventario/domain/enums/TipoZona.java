package com.exodia.inventario.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TipoZona {
    GENERAL("GENERAL"),
    PICKING("PICKING"),
    RESERVA("RESERVA"),
    CUARENTENA("CUARENTENA"),
    DEVOLUCIONES("DEVOLUCIONES"),
    RECIBO("RECIBO"),
    DESPACHO("DESPACHO"),
    MERMA("MERMA"),
    BULK("BULK");

    private final String codigo;
}
