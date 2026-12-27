package com.exodia.inventario.exception;

import java.util.List;

public class CambioSucursalException extends InventarioException {

    public CambioSucursalException(String bodega, List<String> usos) {
        super("INV-SUC-002", 409, "No se puede cambiar la sucursal de la bodega " + bodega + " porque tiene "
                + String.join(", ", usos) + ". Mover existencias entre sucursales es un traslado: "
                + "transfiérelas a una bodega de la otra sucursal");
    }
}
