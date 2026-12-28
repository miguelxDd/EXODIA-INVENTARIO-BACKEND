package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ActualizarConfiguracionProductoRequest;
import com.exodia.inventario.interfaz.dto.response.ConfiguracionProductoResponse;

public interface ConfiguracionProductoService {

    ConfiguracionProductoResponse obtenerOCrear(Long empresaId, Long productoId);

    ConfiguracionProductoResponse actualizar(Long empresaId, Long productoId,
                                               ActualizarConfiguracionProductoRequest request);
}
