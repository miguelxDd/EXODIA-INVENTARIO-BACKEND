package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.vo.Equivalencia;

import java.util.List;

public interface HistorialCambiosUnidad {

    record Paso(long unidadAnteriorId, long unidadNuevaId, Equivalencia factor) {}

    List<Paso> aplicados(long empresaId, long productoId);
}
