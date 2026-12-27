package com.exodia.inventario.exception;

public class VentaNoDespachableException extends InventarioException {

    public VentaNoDespachableException(String mensaje) {
        super("INV-030", 409, mensaje);
    }
}
