package com.exodia.inventario.exception;

public class LoteNoDisponibleException extends InventarioException {

    public LoteNoDisponibleException(String mensaje) {
        super("INV-015", 422, mensaje);
    }
}
