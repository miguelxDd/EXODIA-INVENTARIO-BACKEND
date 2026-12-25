package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ActualizarConfigMermaRequest;
import com.exodia.inventario.interfaz.dto.request.CrearConfigMermaRequest;
import com.exodia.inventario.interfaz.dto.response.ConfigMermaResponse;

import java.util.List;

public interface ConfigMermaService {

    ConfigMermaResponse crear(Long empresaId, CrearConfigMermaRequest request);

    ConfigMermaResponse obtenerPorId(Long empresaId, Long id);

    List<ConfigMermaResponse> listarPorEmpresa(Long empresaId);

    ConfigMermaResponse actualizar(Long empresaId, Long id, ActualizarConfigMermaRequest request);

    void desactivar(Long empresaId, Long id);
}
