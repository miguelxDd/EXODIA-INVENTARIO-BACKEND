package com.exodia.inventario.exception;

public class MotivoRepetidoException extends InventarioException {

    public MotivoRepetidoException(String codigo, boolean inactivo) {
        super("INV-049", 409, "Ya existe un motivo de ajuste con el código " + codigo
                + (inactivo ? ": está inactivo, se puede reactivar" : ""));
    }
}
