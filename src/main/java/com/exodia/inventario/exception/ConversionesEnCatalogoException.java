package com.exodia.inventario.exception;

public class ConversionesEnCatalogoException extends InventarioException {

    public ConversionesEnCatalogoException() {
        super("INV-052", 409, "Las equivalencias entre unidades se administran en Catálogo");
    }
}
