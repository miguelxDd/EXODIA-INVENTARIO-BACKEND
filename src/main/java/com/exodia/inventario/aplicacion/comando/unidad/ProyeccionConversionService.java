package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.repository.catalogo.ProyeccionConversionRepository;

public interface ProyeccionConversionService {

    /** Idempotente por versión; no cambia nada si ya hay una mayor. */
    void proyectar(Long empresaId, Long conversionId, ProyeccionConversionRepository.Datos datos);
}
