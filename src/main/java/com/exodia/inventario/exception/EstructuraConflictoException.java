package com.exodia.inventario.exception;

public class EstructuraConflictoException extends InventarioException {

    public EstructuraConflictoException(String mensaje) {
        super("INV-014", 409, mensaje);
    }
}
