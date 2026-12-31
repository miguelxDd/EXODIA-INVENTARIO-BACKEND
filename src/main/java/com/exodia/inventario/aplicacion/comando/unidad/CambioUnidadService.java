package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.interfaz.dto.request.CrearCambioUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.CambioUnidadResponse;

import java.util.Optional;
import java.util.UUID;

public interface CambioUnidadService {

    CambioUnidadResponse simular(Long empresaId, CrearCambioUnidadRequest request);

    CambioUnidadResponse preparar(Long empresaId, UUID cambioId, CrearCambioUnidadRequest request);

    CambioUnidadResponse aplicar(Long empresaId, UUID cambioId);

    CambioUnidadResponse finalizar(Long empresaId, UUID cambioId);

    Optional<CambioUnidadResponse> liberar(Long empresaId, UUID cambioId);

    CambioUnidadResponse consultar(Long empresaId, UUID cambioId);
}
