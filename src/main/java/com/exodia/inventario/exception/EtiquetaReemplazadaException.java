package com.exodia.inventario.exception;

import lombok.Getter;

@Getter
public class EtiquetaReemplazadaException extends InventarioException {

    private final String codigoNuevo;

    public EtiquetaReemplazadaException(String codigoNuevo) {
        super("INV-041", 410, codigoNuevo == null ? "Etiqueta reemplazada"
                : "Etiqueta reemplazada por " + codigoNuevo);
        this.codigoNuevo = codigoNuevo;
    }
}
