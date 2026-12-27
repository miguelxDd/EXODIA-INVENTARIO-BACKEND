package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ActualizarUnidadRequest;
import com.exodia.inventario.interfaz.dto.request.CrearUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.UnidadResponse;
import com.exodia.inventario.interfaz.dto.response.UsoUnidadResponse;

import java.util.List;

/**
 * Servicio CRUD para unidades de medida.
 */
public interface UnidadService {

    UnidadResponse crear(Long empresaId, CrearUnidadRequest request);

    UnidadResponse obtenerPorId(Long empresaId, Long unidadId);

    List<UnidadResponse> listarPorEmpresa(Long empresaId, boolean incluirInactivas);

    UsoUnidadResponse uso(Long empresaId, Long unidadId);

    UnidadResponse actualizar(Long empresaId, Long unidadId, ActualizarUnidadRequest request);

    void desactivar(Long empresaId, Long unidadId);
}
