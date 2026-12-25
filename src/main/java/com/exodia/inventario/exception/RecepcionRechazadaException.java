package com.exodia.inventario.exception;

public class RecepcionRechazadaException extends InventarioException {

    public RecepcionRechazadaException(String mensaje) {
        super("INV-013", 409, mensaje);
    }
}
