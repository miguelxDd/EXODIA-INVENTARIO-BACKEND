package com.exodia.inventario.exception;

public class UbicacionNoAdmiteException extends InventarioException {

    public UbicacionNoAdmiteException(String mensaje) {
        super("INV-047", 422, mensaje);
    }
}
