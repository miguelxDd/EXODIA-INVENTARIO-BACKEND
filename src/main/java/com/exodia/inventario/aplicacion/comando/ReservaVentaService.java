package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ReservarPedidoRequest;
import com.exodia.inventario.interfaz.dto.request.ReservarVentaRequest;
import com.exodia.inventario.interfaz.dto.request.TraspasarReservaRequest;
import com.exodia.inventario.interfaz.dto.response.ReservasVentaResponse;

public interface ReservaVentaService {

    /** Todo o nada, e idempotente por venta y línea. */
    ReservasVentaResponse reservar(Long empresaId, ReservarVentaRequest request);

    ReservasVentaResponse liberar(Long empresaId, Long ventaId);

    ReservasVentaResponse consultar(Long empresaId, Long ventaId);

    /** Las mismas reglas para un pedido, que todavía no tiene venta. */
    ReservasVentaResponse reservarPedido(Long empresaId, ReservarPedidoRequest request);

    ReservasVentaResponse liberarPedido(Long empresaId, Long pedidoId);

    ReservasVentaResponse consultarPedido(Long empresaId, Long pedidoId);

    /** Lo apartado para el pedido pasa a la venta sin soltarlo; repetir no cambia nada. */
    ReservasVentaResponse traspasar(Long empresaId, Long pedidoId, TraspasarReservaRequest request);
}
