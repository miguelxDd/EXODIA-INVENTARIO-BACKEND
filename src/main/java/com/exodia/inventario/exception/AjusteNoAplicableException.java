package com.exodia.inventario.exception;

public class AjusteNoAplicableException extends InventarioException {

    public AjusteNoAplicableException(String mensaje) {
        super("INV-054", 409, mensaje);
    }
}
