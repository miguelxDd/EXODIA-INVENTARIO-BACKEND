package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.vo.BloqueoCambio;

import java.util.List;

public interface ReglaBloqueoCambio {

    List<BloqueoCambio> revisar(long empresaId, long productoId);
}
