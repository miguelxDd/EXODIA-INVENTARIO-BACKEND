package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.interfaz.dto.response.LecturaResponse;

import java.util.Optional;

public interface ResolutorLectura {

    Optional<LecturaResponse> resolver(Long empresaId, String codigo);
}
