package com.exodia.inventario.aplicacion.comando.salida;

import com.exodia.inventario.domain.modelo.picking.OrdenPicking;
import com.exodia.inventario.infraestructura.integracion.VentasAdapter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** La venta puede haberse anulado o cambiado entre la creación de la orden y su surtido. */
@Component
@RequiredArgsConstructor
public class ValidadorVentaPicking {

    private final VentasAdapter ventas;

    public void exigir(OrdenPicking orden) {
        ventas.validarPedidoDespachable(orden.getEmpresa().getId(), orden.getReferenciaId(), orden.getBodega().getId(),
                orden.getLineas().stream()
                        .map(l -> new VentasAdapter.LineaVentaSolicitud(
                                l.getProductoId(), l.getUnidad().getId(), l.getCantidadSolicitada()))
                        .toList());
    }
}
