package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.response.BodegaResponse;

public interface SucursalPendienteService {

    BodegaResponse asignar(Long empresaId, Long bodegaId, Long sucursalId);
}
