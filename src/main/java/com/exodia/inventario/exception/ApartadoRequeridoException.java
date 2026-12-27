package com.exodia.inventario.exception;

public class ApartadoRequeridoException extends InventarioException {

    public ApartadoRequeridoException() {
        super("INV-046", 422, "La empresa exige apartar en la zona de merma antes de dar de baja");
    }
}
