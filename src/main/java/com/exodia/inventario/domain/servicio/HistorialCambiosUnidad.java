package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.vo.Equivalencia;

import java.util.List;

public interface HistorialCambiosUnidad {

    record Paso(long unidadAnteriorId, long unidadNuevaId, Equivalencia factor) {}

    /** Cambios ya aplicados al producto, del más antiguo al más reciente. */
    List<Paso> aplicados(long empresaId, long productoId);
}
