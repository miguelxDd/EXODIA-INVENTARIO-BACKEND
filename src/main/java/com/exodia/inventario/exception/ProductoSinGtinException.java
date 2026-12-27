package com.exodia.inventario.exception;

public class ProductoSinGtinException extends InventarioException {
    public ProductoSinGtinException() {
        super("INV-038", 422, "El producto no tiene GTIN; usa Code 128");
    }
}
