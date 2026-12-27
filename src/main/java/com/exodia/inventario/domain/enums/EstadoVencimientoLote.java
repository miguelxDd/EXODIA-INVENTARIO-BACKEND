package com.exodia.inventario.domain.enums;

import java.time.LocalDate;

public enum EstadoVencimientoLote {
    VIGENTE,
    POR_VENCER,
    VENCIDO,
    SIN_VENCIMIENTO;

    public static EstadoVencimientoLote de(LocalDate vencimiento, LocalDate hoy, int diasAviso) {
        if (vencimiento == null) return SIN_VENCIMIENTO;
        if (vencimiento.isBefore(hoy)) return VENCIDO;
        return vencimiento.isAfter(hoy.plusDays(diasAviso)) ? VIGENTE : POR_VENCER;
    }
}
