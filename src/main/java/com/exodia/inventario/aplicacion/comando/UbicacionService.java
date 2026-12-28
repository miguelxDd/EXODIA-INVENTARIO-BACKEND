package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ActualizarUbicacionRequest;
import com.exodia.inventario.interfaz.dto.request.CrearUbicacionRequest;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;

import java.util.List;

/**
 * Servicio CRUD para ubicaciones.
 */
public interface UbicacionService {

    UbicacionResponse crear(Long empresaId, CrearUbicacionRequest request);

    UbicacionResponse obtenerPorId(Long empresaId, Long ubicacionId);

    List<UbicacionResponse> listarPorBodega(Long empresaId, Long bodegaId, boolean incluirInactivas);

    UbicacionResponse actualizar(Long empresaId, Long ubicacionId, ActualizarUbicacionRequest request);

    void desactivar(Long empresaId, Long ubicacionId);

    com.exodia.inventario.interfaz.dto.response.VistaPreviaUbicacionResponse vistaPrevia(Long empresaId,
            com.exodia.inventario.interfaz.dto.request.CrearUbicacionRequest request);
}
