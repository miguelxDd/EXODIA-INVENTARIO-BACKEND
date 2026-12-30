package com.exodia.inventario.domain.enums;

/** Lo que pertenece a una o varias bodegas y por eso está sujeto al alcance del usuario. */
public enum RecursoBodega {
    BODEGA,
    UBICACION,
    NODO,
    CONTENEDOR,
    /** Por código de barras o SSCC. */
    CONTENEDOR_CODIGO,
    RECEPCION,
    AJUSTE,
    PICKING,
    CONTEO,
    RESERVA,
    MERMA,
    MAXIMO_MINIMO,
    CONFIG_MERMA,
    /** Basta el origen o el destino: verla. */
    TRANSFERENCIA(true),
    TRANSFERENCIA_ORIGEN,
    TRANSFERENCIA_DESTINO,
    /** Basta que parte del lote esté a la vista: consultarlo. */
    LOTE(true),
    /** Cambiar el lote afecta a todas sus bodegas. */
    LOTE_COMPLETO,
    SALIDA_VENTA,
    RESERVAS_VENTA,
    RESERVAS_PEDIDO;

    private final boolean bastaUna;

    RecursoBodega() {
        this(false);
    }

    RecursoBodega(boolean bastaUna) {
        this.bastaUna = bastaUna;
    }

    public boolean bastaUna() {
        return bastaUna;
    }
}
