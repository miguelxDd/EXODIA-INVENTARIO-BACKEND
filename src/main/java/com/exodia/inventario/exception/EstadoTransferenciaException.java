package com.exodia.inventario.exception;

public class EstadoTransferenciaException extends InventarioException {

    public EstadoTransferenciaException(String estadoActual, String estadoSolicitado) {
        super(
            "INV-005",
            400,
            String.format(
                "Transición de estado inválida: no se puede pasar de '%s' a '%s'",
                estadoActual, estadoSolicitado
            )
        );
    }
}
