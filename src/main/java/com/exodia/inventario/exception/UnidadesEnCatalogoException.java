package com.exodia.inventario.exception;

public class UnidadesEnCatalogoException extends InventarioException {

    public UnidadesEnCatalogoException() {
        super("INV-034", 409, "Las unidades se administran en Catálogo");
    }
}
