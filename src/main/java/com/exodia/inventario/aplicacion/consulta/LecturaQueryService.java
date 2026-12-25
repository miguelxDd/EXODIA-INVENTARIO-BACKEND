package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.LecturaResponse;

public interface LecturaQueryService {

    LecturaResponse resolver(Long empresaId, String codigo);
}
