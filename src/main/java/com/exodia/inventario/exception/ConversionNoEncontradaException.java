package com.exodia.inventario.exception;

public class ConversionNoEncontradaException extends InventarioException {

    public ConversionNoEncontradaException(String unidadOrigen, String unidadDestino) {
        super(
            "INV-006",
            404,
            String.format("No se encontró conversión de %s a %s", unidadOrigen, unidadDestino)
        );
    }
}
