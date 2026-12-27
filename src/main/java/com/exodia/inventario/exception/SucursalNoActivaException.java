package com.exodia.inventario.exception;

public class SucursalNoActivaException extends InventarioException {

    private SucursalNoActivaException(String mensaje) {
        super("INV-SUC-001", 422, mensaje);
    }

    public static SucursalNoActivaException inexistente() {
        return new SucursalNoActivaException("La sucursal indicada no existe en esta empresa");
    }

    public static SucursalNoActivaException inactiva(String nombre) {
        return new SucursalNoActivaException("La sucursal «" + nombre + "» no está activa");
    }
}
