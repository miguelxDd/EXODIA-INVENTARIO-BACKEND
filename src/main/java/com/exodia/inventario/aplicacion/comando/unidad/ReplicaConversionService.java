package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.repository.catalogo.ReplicaConversionRepository;

public interface ReplicaConversionService {

    /** Idempotente por versión; no cambia nada si ya hay una mayor. */
    void proyectar(Long empresaId, Long conversionId, ReplicaConversionRepository.Datos datos);
}
