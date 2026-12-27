package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.vo.BloqueoCambio;

import java.util.List;

/** Condición que impide cambiar la unidad base de un producto. Una regla nueva es un bean más. */
public interface ReglaBloqueoCambio {

    List<BloqueoCambio> revisar(long empresaId, long productoId);
}
