package com.exodia.inventario.exception;

public class CambioUnidadConflictoException extends InventarioException {

    public CambioUnidadConflictoException(String mensaje) {
        super("INV-037", 409, mensaje);
    }
}
