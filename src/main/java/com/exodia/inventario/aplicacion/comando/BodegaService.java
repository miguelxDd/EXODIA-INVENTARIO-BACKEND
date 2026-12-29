package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ActualizarBodegaRequest;
import com.exodia.inventario.interfaz.dto.request.CrearBodegaRequest;
import com.exodia.inventario.interfaz.dto.response.BodegaResponse;

import java.util.List;

/**
 * Servicio CRUD para bodegas.
 */
public interface BodegaService {

    BodegaResponse crear(Long empresaId, CrearBodegaRequest request);

    BodegaResponse obtenerPorId(Long empresaId, Long bodegaId);

    /** Para quien debe distinguir una bodega desactivada de una que no existe. */
    BodegaResponse obtenerAunDesactivada(Long empresaId, Long bodegaId);

    List<BodegaResponse> listarPorEmpresa(Long empresaId, Long sucursalId);

    BodegaResponse actualizar(Long empresaId, Long bodegaId, ActualizarBodegaRequest request);

    void desactivar(Long empresaId, Long bodegaId);
}
