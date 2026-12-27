package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ActualizarConfigAlmacenRequest;
import com.exodia.inventario.interfaz.dto.request.ActualizarUbicacionesDefectoRequest;
import com.exodia.inventario.interfaz.dto.response.ConfigAlmacenResponse;
import com.exodia.inventario.interfaz.dto.response.UbicacionesDefectoResponse;

public interface ConfiguracionAlmacenService {

    ConfigAlmacenResponse obtener(Long empresaId);

    ConfigAlmacenResponse actualizar(Long empresaId, ActualizarConfigAlmacenRequest request);

    UbicacionesDefectoResponse defectos(Long empresaId, Long bodegaId);

    UbicacionesDefectoResponse actualizarDefectos(Long empresaId, Long bodegaId,
                                                  ActualizarUbicacionesDefectoRequest request);
}
