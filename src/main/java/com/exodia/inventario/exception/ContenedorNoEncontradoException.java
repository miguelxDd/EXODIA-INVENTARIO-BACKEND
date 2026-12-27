package com.exodia.inventario.exception;

public class ContenedorNoEncontradoException extends InventarioException {

    public ContenedorNoEncontradoException(Long id) {
        super(
            "INV-003",
            404,
            "No se encontró el contenedor"
        );
    }

    public ContenedorNoEncontradoException(String codigoBarras) {
        super(
            "INV-003",
            404,
            String.format("No se encontró el contenedor con el código de barras '%s'", codigoBarras)
        );
    }
}
