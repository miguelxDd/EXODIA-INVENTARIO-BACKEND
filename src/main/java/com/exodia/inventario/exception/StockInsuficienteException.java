package com.exodia.inventario.exception;

import java.math.BigDecimal;

public class StockInsuficienteException extends InventarioException {

    public StockInsuficienteException(Long contenedorId, BigDecimal solicitada, BigDecimal disponible) {
        super(
            "INV-001",
            422,
            String.format(
                "Stock insuficiente en el contenedor: solicitada=%s, disponible=%s",
                solicitada.toPlainString(), disponible.toPlainString()
            )
        );
    }

    private StockInsuficienteException(String mensaje) {
        super("INV-001", 422, mensaje);
    }

    public static StockInsuficienteException deProducto(String producto, BigDecimal solicitada, BigDecimal disponible) {
        return new StockInsuficienteException("Stock insuficiente del " + producto + ": solicitada="
                + solicitada.toPlainString() + ", disponible=" + disponible.toPlainString());
    }
}
