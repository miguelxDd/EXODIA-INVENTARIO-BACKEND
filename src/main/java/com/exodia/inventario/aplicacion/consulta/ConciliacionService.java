package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.ConciliacionResponse;

import java.util.List;

public interface ConciliacionService {

    ConciliacionResponse conciliar(Long empresaId);

    ConciliacionResponse conciliarYRegistrar(Long empresaId);

    List<Long> empresasActivas();
}
