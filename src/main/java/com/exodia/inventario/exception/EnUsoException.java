package com.exodia.inventario.exception;

public class EnUsoException extends InventarioException {

    public EnUsoException(String mensaje) {
        super("INV-030", 409, mensaje);
    }
}
