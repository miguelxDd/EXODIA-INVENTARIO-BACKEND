package com.exodia.inventario.util;

public final class InventarioConstantes {

    private InventarioConstantes() {
    }

    public static final int MAX_RESULTADOS_PAGINA = 100;
    public static final int TAMANIO_PAGINA_DEFAULT = 20;

    public static final String BARCODE_PREFIJO_DEFAULT = "INV";
    public static final int BARCODE_LONGITUD_SECUENCIA = 8;

    public static final int MAX_ELEMENTOS_GENERACION = 5000;
    public static final int MAX_ETIQUETAS_LOTE = 500;
    public static final int MAX_PRODUCTOS_POR_CONSULTA = 100;

    public static final int ESCALA_CANTIDAD = 6;
    public static final int ESCALA_PRECIO = 6;
    public static final int PRECISION_MONETARIA = 18;

    public static final int HORAS_EXPIRACION_RESERVA_DEFAULT = 48;

    public static final int DIAS_ALERTA_VENCIMIENTO = 90;

    public static final String ESTADO_RESERVA_PENDIENTE = "PENDIENTE";
    public static final String ESTADO_RESERVA_PARCIAL = "PARCIAL";
    public static final String ESTADO_RESERVA_CUMPLIDA = "CUMPLIDA";
    public static final String ESTADO_RESERVA_CANCELADA = "CANCELADA";
    public static final String ESTADO_RESERVA_EXPIRADA = "EXPIRADA";

    public static final String ESTADO_RECEPCION_CONFIRMADO = "CONFIRMADO";

    public static final int BATCH_SIZE = 50;
}
