package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.ConciliacionResponse;

import java.util.List;

public interface ConciliacionService {

    ConciliacionResponse conciliar(Long empresaId);

    /** Concilia y, si algo no cuadra, deja el evento {@code inventario.conciliacion.diferencia} en el outbox. */
    ConciliacionResponse conciliarYRegistrar(Long empresaId);

    List<Long> empresasActivas();
}
