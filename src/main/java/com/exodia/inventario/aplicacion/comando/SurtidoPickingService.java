package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.SurtirPickingRequest;
import com.exodia.inventario.interfaz.dto.response.OrdenPickingResponse;
import com.exodia.inventario.interfaz.dto.response.PickingReservaResponse;

import java.util.List;

public interface SurtidoPickingService {

    OrdenPickingResponse surtir(Long empresaId, Long ordenId, Long lineaId, SurtirPickingRequest request);

    OrdenPickingResponse cerrar(Long empresaId, Long ordenId, String motivo);

    List<PickingReservaResponse> reservas(Long empresaId, Long ordenId);
}
