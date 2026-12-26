package com.exodia.inventario.exception;

public class RespaldoConflictoException extends InventarioException {

    public RespaldoConflictoException() {
        super("INV-017", 409, "El movimiento ya tiene un documento de respaldo distinto");
    }
}
