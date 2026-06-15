package com.exodia.inventario.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RegimenTemperatura {
    SECO("SECO"),
    REFRIGERADO("REFRIGERADO"),
    CONGELADO("CONGELADO"),
    CONTROLADO("CONTROLADO");

    private final String codigo;
}
