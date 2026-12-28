package com.exodia.inventario.exception;

public class ReservaVentaException extends InventarioException {

    private ReservaVentaException(String codigo, String mensaje) {
        super(codigo, 409, mensaje);
    }

    public static ReservaVentaException ventaDespachada() {
        return new ReservaVentaException("INV-050", "La venta ya se despachó: no admite reservas");
    }

    public static ReservaVentaException lineaDistinta() {
        return new ReservaVentaException("INV-051",
                "La línea ya tiene una reserva con otro producto o cantidad: libera la venta y vuelve a reservar");
    }
}
