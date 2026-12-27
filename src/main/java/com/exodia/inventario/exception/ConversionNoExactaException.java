package com.exodia.inventario.exception;

public class ConversionNoExactaException extends InventarioException {

    public ConversionNoExactaException(String unidad) {
        super("INV-035", 422, "La unidad " + unidad + " no admite fracciones: la conversión no es exacta");
    }
}
