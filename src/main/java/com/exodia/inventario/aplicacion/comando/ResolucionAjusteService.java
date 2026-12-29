package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.response.AjusteResponse;

public interface ResolucionAjusteService {

    AjusteResponse aprobar(Long empresaId, Long ajusteId, Long version);

    AjusteResponse rechazar(Long empresaId, Long ajusteId, Long version, String motivo);
}
