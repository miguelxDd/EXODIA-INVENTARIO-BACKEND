package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.vo.DatosUnidad;

import java.util.Optional;

public interface UnidadCatalogoAdapter {

    /** Vacío si Catálogo no la tiene en la empresa; cualquier otra falla se propaga. */
    Optional<DatosUnidad> buscar(Long empresaId, Long unidadId);
}
