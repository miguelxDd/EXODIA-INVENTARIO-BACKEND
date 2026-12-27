package com.exodia.inventario.exception;

public class EstructuraNoDisponibleException extends InventarioException {

    public EstructuraNoDisponibleException() {
        super("INV-SUC-003", 503, "No se pueden consultar las sucursales en Configuración; inténtalo de nuevo");
    }
}
