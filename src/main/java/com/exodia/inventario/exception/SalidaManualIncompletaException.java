package com.exodia.inventario.exception;

public class SalidaManualIncompletaException extends InventarioException {

    public SalidaManualIncompletaException(String producto) {
        super("INV-016", 400, "La política de salida es MANUAL: indica el contenedor o el lote del "
                + producto);
    }
}
