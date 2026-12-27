package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.vo.MedidaUnidad;

import java.util.Optional;

public interface MedidasUnidad {

    Optional<MedidaUnidad> medida(long empresaId, long unidadId);
}
