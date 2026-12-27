package com.exodia.inventario.exception;

public class TipoNoDisponibleException extends InventarioException {

    public TipoNoDisponibleException(String mensaje) {
        super("INV-043", 422, mensaje);
    }
}
