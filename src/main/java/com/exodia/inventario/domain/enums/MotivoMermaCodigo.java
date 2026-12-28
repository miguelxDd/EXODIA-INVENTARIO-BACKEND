package com.exodia.inventario.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MotivoMermaCodigo {
    DANO_OPERATIVO("DANO_OPERATIVO", "Daño operativo"),
    ROTURA("ROTURA", "Rotura"),
    VENCIMIENTO("VENCIMIENTO", "Vencimiento"),
    RECEPCION("RECEPCION", "Recepción"),
    CALIDAD("CALIDAD", "Calidad"),
    AJUSTE_ADMINISTRATIVO("AJUSTE_ADMINISTRATIVO", "Ajuste administrativo"),
    OTRO("OTRO", "Otro");

    private final String codigo;
    private final String nombre;
}
