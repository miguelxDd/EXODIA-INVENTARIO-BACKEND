package com.exodia.inventario.exception;

public class AprobacionPropiaException extends InventarioException {

    public AprobacionPropiaException() {
        this("Quien contó no puede aprobar este conteo: lo debe aplicar otra persona");
    }

    public AprobacionPropiaException(String mensaje) {
        super("INV-048", 409, mensaje);
    }
}
