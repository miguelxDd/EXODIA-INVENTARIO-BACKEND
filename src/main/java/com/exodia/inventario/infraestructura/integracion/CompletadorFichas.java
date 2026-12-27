package com.exodia.inventario.infraestructura.integracion;

/** Punto para que las tareas completen fichas desde Catálogo cuando tengan identidad de servicio. */
public interface CompletadorFichas {
    void completar(Long empresaId);
}
