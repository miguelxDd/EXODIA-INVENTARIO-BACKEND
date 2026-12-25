package com.exodia.inventario.exception;

public class EntidadNoEncontradaException extends InventarioException {

    public EntidadNoEncontradaException(String entidad, Long id) {
        super(
            "INV-010",
            404,
            String.format("%s con id %d no encontrado", entidad, id)
        );
    }

    public EntidadNoEncontradaException(String entidad, String referencia) {
        super("INV-010", 404, String.format("%s '%s' no encontrado", entidad, referencia));
    }
}
