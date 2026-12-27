package com.exodia.inventario.exception;

public class LoteDuplicadoException extends InventarioException {

    public LoteDuplicadoException(String numeroLote) {
        super("INV-031", 409, "Ya existe otro lote " + numeroLote + " para ese producto");
    }
}
