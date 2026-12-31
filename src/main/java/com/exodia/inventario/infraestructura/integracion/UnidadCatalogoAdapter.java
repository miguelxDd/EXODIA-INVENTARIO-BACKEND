package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.vo.DatosUnidad;

import java.util.Optional;

public interface UnidadCatalogoAdapter {

    Optional<DatosUnidad> buscar(Long empresaId, Long unidadId);
}
