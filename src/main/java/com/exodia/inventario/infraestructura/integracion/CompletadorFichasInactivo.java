package com.exodia.inventario.infraestructura.integracion;

import org.springframework.stereotype.Component;

/** Las tareas no tienen sesión: hoy solo se usan las fichas ya vistas. */
@Component
public class CompletadorFichasInactivo implements CompletadorFichas {
    @Override
    public void completar(Long empresaId) {
    }
}
