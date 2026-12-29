package com.exodia.inventario.exception;

public class ContenedorFueraDeBodegaException extends InventarioException {

    public ContenedorFueraDeBodegaException(String codigoBarras, String bodega) {
        super("INV-055", 422, "El contenedor " + codigoBarras + " no está en la bodega " + bodega
                + " del ajuste");
    }
}
