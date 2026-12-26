package com.exodia.inventario.exception;

public class SalidaManualIncompletaException extends InventarioException {

    public SalidaManualIncompletaException(Long productoId) {
        super("INV-016", 400, "La politica de salida es MANUAL: indica el contenedor o el lote del producto "
                + productoId);
    }
}
