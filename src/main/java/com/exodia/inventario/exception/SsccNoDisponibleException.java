package com.exodia.inventario.exception;

public class SsccNoDisponibleException extends InventarioException {
    public SsccNoDisponibleException(String mensaje) {
        super("INV-039", 422, mensaje);
    }
}
