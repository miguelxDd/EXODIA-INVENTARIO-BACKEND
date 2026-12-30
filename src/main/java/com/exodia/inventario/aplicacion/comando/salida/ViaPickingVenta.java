package com.exodia.inventario.aplicacion.comando.salida;

import com.exodia.inventario.exception.OperacionInvalidaException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** La venta sale por Ventas; un picking de venta nuevo sería una segunda salida que Ventas no ve. */
@Component
public class ViaPickingVenta {
    @Value("${inventario.picking.venta-habilitado:false}")
    private boolean habilitada;

    public void exigirHabilitada() {
        if (!habilitada) {
            throw new OperacionInvalidaException("La mercadería de una venta se despacha desde Ventas: abre la "
                    + "venta y pulsa «Despachar»");
        }
    }
}
