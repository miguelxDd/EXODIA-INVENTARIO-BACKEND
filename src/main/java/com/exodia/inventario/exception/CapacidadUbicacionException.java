package com.exodia.inventario.exception;

public class CapacidadUbicacionException extends InventarioException {

    public CapacidadUbicacionException(String ubicacion, int maximo) {
        super("INV-045", 422, "La ubicación " + ubicacion + " ya tiene su máximo de " + maximo + " contenedores");
    }
}
