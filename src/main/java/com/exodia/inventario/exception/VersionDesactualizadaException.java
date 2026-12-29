package com.exodia.inventario.exception;

public class VersionDesactualizadaException extends InventarioException {

    public VersionDesactualizadaException() {
        super("INV-008", 409, "Conflicto de concurrencia: el registro fue modificado por otro usuario");
    }
}
