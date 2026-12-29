package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.response.BodegaResponse;

public interface SucursalPendienteService {

    /** Solo para bodegas sin sucursal; repetir la misma asignación no cambia nada. */
    BodegaResponse asignar(Long empresaId, Long bodegaId, Long sucursalId);
}
