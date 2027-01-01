package com.exodia.inventario.exception;

public class ConsumoYaLiquidadoException extends InventarioException {

    public ConsumoYaLiquidadoException(long movimientoId) {
        super("INV-060", 409, "El consumo " + movimientoId + " ya se liquidó");
    }
}
