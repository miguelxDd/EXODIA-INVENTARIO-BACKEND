package com.exodia.inventario.infraestructura.integracion;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Ventas simulado para pruebas: acepta cualquier venta.
 */
@Component
@ConditionalOnProperty(name = "inventario.ventas.adaptador", havingValue = "simulado")
@Slf4j
public class VentasAdapterStub implements VentasAdapter {

    @Override
    public void validarPedidoDespachable(Long empresaId,
                                         Long pedidoId,
                                         Long bodegaId,
                                         List<LineaVentaSolicitud> lineas) {
        log.info("Stub ventas: validar picking empresa={}, pedido={}, lineas={}",
                empresaId, pedidoId, lineas.size());
    }

    @Override
    public void validarVentaFacturada(Long empresaId,
                                      Long ventaId,
                                      Long bodegaId,
                                      List<LineaVentaSolicitud> lineas) {
        log.info("Stub ventas: validar ajuste por venta empresa={}, venta={}, lineas={}",
                empresaId, ventaId, lineas.size());
    }

    @Override
    public java.util.Optional<String> recibirDevolucion(Long empresaId, Long ventaId, String referencia,
                                                        List<LineaVentaSolicitud> lineas) {
        return java.util.Optional.empty();
    }

    @Override
    public void confirmarDevolucion(Long empresaId, Long ventaId, String referencia) {
    }
}
