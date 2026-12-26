package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.LecturaResponse;

import java.util.Optional;

public interface LecturaQueryService {

    Optional<LecturaResponse> buscar(Long empresaId, String codigo);

    LecturaResponse resolver(Long empresaId, String codigo);
}
