package com.exodia.inventario.exception;

public class CuarentenaSinMotivoException extends InventarioException {

    public CuarentenaSinMotivoException(String ubicacion) {
        super("INV-044", 422, "Indica el motivo: entrar o salir de la cuarentena (ubicación " + ubicacion + ") lo exige");
    }
}
