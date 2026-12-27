package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.domain.modelo.catalogo.Unidad;

import java.util.Optional;

public interface LocalizadorUnidad {

    /** Puede devolver una unidad de otra empresa: quien llama la filtra. */
    Optional<Unidad> buscar(Long empresaId, Long unidadId);
}
