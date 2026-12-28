package com.exodia.inventario.exception;

public class BarcodeDuplicadoException extends InventarioException {

    public BarcodeDuplicadoException(String codigoBarras) {
        super(
            "INV-002",
            409,
            String.format("El código de barras '%s' ya existe en el sistema", codigoBarras)
        );
    }
}
