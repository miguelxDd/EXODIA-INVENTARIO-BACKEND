package com.exodia.inventario.exception;

public class CierreConflictoException extends InventarioException {

    public CierreConflictoException(String mensaje) {
        super("INV-018", 409, mensaje);
    }
}
