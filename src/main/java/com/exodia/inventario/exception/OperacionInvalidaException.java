package com.exodia.inventario.exception;

public class OperacionInvalidaException extends InventarioException {

    public OperacionInvalidaException(String mensaje) {
        super("INV-004", 400, mensaje);
    }
}
