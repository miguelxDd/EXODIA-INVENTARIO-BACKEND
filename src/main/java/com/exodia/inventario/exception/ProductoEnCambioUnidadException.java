package com.exodia.inventario.exception;

public class ProductoEnCambioUnidadException extends InventarioException {

    /** {@code producto} es «SKU · nombre», o nulo si no se conoce. */
    public ProductoEnCambioUnidadException(String numero, String producto) {
        super("INV-036", 409, "Producto en cambio de unidad (" + numero + ")"
                + (producto == null ? "" : ": " + producto));
    }
}
