package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearOrdenPickingRequest;
import com.exodia.inventario.interfaz.dto.response.OrdenPickingResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PickingService {

    OrdenPickingResponse crear(Long empresaId, CrearOrdenPickingRequest request);

    OrdenPickingResponse ejecutar(Long empresaId, Long ordenId);

    OrdenPickingResponse obtenerPorId(Long empresaId, Long ordenId);

    Page<OrdenPickingResponse> listarPorEmpresa(Long empresaId,
            com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest filtro, Pageable pageable);

    OrdenPickingResponse cancelar(Long empresaId, Long ordenId);
}
