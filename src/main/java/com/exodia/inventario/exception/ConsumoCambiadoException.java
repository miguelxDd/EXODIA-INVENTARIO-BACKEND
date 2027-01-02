package com.exodia.inventario.exception;

import java.math.BigDecimal;

public class ConsumoCambiadoException extends InventarioException {

    public ConsumoCambiadoException(long movimientoId, BigDecimal pendiente) {
        super("INV-061", 409, "El consumo " + movimientoId + " cambió por una devolución: quedan "
                + pendiente.stripTrailingZeros().toPlainString() + " por liquidar");
    }
}
