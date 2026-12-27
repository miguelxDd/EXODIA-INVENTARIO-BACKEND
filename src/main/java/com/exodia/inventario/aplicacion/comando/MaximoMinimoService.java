package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.enums.EstadoStock;
import com.exodia.inventario.interfaz.dto.request.CrearMaximoMinimoRequest;
import com.exodia.inventario.interfaz.dto.request.ActualizarMaximoMinimoRequest;
import com.exodia.inventario.interfaz.dto.response.MaximoMinimoResponse;

import java.util.List;

public interface MaximoMinimoService {

    MaximoMinimoResponse crear(Long empresaId, CrearMaximoMinimoRequest request);

    MaximoMinimoResponse obtenerPorId(Long empresaId, Long id);

    List<MaximoMinimoResponse> listar(Long empresaId, Long bodegaId, Long productoId, EstadoStock estado);

    MaximoMinimoResponse actualizar(Long empresaId, Long id, ActualizarMaximoMinimoRequest request);

    void desactivar(Long empresaId, Long id);
}
