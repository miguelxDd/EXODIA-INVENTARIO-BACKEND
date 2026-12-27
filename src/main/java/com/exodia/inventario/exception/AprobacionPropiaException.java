package com.exodia.inventario.exception;

public class AprobacionPropiaException extends InventarioException {

    public AprobacionPropiaException() {
        super("INV-048", 409, "Quien contó no puede aprobar este conteo: lo debe aplicar otra persona");
    }
}
