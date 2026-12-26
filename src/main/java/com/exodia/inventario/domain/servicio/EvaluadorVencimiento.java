package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.enums.SemaforoVencimiento;

import java.time.LocalDate;

public record EvaluadorVencimiento(LocalDate hoy, int diasCritico, int diasAlerta) {

    public SemaforoVencimiento evaluar(LocalDate vencimiento) {
        if (vencimiento == null) return SemaforoVencimiento.SIN_VENCIMIENTO;
        if (vencimiento.isBefore(hoy)) return SemaforoVencimiento.VENCIDO;
        if (!vencimiento.isAfter(hoy.plusDays(diasCritico))) return SemaforoVencimiento.CRITICO;
        if (!vencimiento.isAfter(hoy.plusDays(diasAlerta))) return SemaforoVencimiento.PROXIMO;
        return SemaforoVencimiento.VIGENTE;
    }
}
