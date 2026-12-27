package com.exodia.inventario.exception;

public class AccesoDenegadoException extends InventarioException {

    public AccesoDenegadoException() {
        super("INV-403", 403, "No tiene permiso para esta operación");
    }
}
