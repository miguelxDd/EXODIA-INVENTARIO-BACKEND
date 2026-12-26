package com.exodia.inventario.domain.enums;

public enum ClaseCosto {
    ENTRADA, ENTRADA_AL_PROMEDIO, SALIDA, REVALORIZACION, INTERNO;

    public static ClaseCosto de(TipoOperacionCodigo tipo) {
        return switch (tipo) {
            case RECEPCION, SALDO_INICIAL, INGRESO_PRODUCCION -> ENTRADA;
            case AJUSTE_POSITIVO, CONTEO_POSITIVO -> ENTRADA_AL_PROMEDIO;
            case PICKING, AJUSTE_NEGATIVO, AJUSTE_VENTA, MERMA, CONTEO_NEGATIVO -> SALIDA;
            case AJUSTE_INFORMATIVO -> REVALORIZACION;
            case SALIDA_TRANSFERENCIA, ENTRADA_TRANSFERENCIA, SALIDA_MOVIMIENTO, ENTRADA_MOVIMIENTO,
                 SALIDA_CONVERSION, ENTRADA_CONVERSION -> INTERNO;
        };
    }
}
