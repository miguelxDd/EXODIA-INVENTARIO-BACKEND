package com.exodia.inventario.exception;

public class SucursalYaAsignadaException extends InventarioException {

    public SucursalYaAsignadaException(String bodega) {
        super("INV-SUC-004", 409, "La bodega " + bodega + " ya tiene sucursal; para cambiarla edita la bodega");
    }
}
