package com.exodia.inventario.exception;

public class TipoNoDesactivableException extends InventarioException {

    public TipoNoDesactivableException(String nombre, String motivo) {
        super("INV-042", 409, "No se puede desactivar " + nombre + ": " + motivo);
    }
}
