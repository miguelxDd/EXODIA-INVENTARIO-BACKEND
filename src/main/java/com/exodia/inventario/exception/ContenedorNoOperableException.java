package com.exodia.inventario.exception;

public class ContenedorNoOperableException extends InventarioException {

    public ContenedorNoOperableException(String codigoBarras, String estadoActual) {
        super(
            "INV-012",
            409,
            String.format(
                "El contenedor %s no es operable en su estado actual '%s'",
                codigoBarras, estadoActual
            )
        );
    }
}
