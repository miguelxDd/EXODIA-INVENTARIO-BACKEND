package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ReservarVentaRequest;
import com.exodia.inventario.interfaz.dto.response.ReservasVentaResponse;

public interface ReservaVentaService {

    /** Todo o nada, e idempotente por venta y línea. */
    ReservasVentaResponse reservar(Long empresaId, ReservarVentaRequest request);

    ReservasVentaResponse liberar(Long empresaId, Long ventaId);

    ReservasVentaResponse consultar(Long empresaId, Long ventaId);
}
