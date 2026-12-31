package com.exodia.inventario.exception;

import lombok.Getter;

@Getter
public abstract class InventarioException extends RuntimeException {

    private final String codigoError;
    private final int httpStatus;
    private String campo;

    protected InventarioException(String codigoError, int httpStatus, String mensaje) {
        super(mensaje);
        this.codigoError = codigoError;
        this.httpStatus = httpStatus;
    }

    public InventarioException enCampo(String campo) {
        this.campo = campo;
        return this;
    }
}
