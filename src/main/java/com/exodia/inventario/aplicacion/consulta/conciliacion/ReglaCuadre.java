package com.exodia.inventario.aplicacion.consulta.conciliacion;

import com.exodia.inventario.interfaz.dto.response.ConciliacionResponse.Diferencia;

import java.util.List;

public interface ReglaCuadre {

    String codigo();

    int invariante();

    String descripcion();

    List<Diferencia> evaluar(Long empresaId, int limite);
}
