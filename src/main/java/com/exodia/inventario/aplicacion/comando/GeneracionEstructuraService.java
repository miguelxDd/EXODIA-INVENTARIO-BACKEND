package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.GenerarEstructuraRequest;
import com.exodia.inventario.interfaz.dto.response.GeneracionEstructuraResponse;

public interface GeneracionEstructuraService {

    GeneracionEstructuraResponse generar(Long empresaId, Long bodegaId, GenerarEstructuraRequest request);
}
