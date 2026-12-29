package com.exodia.inventario.aplicacion.comando.costeo;

import com.exodia.inventario.domain.enums.OrigenCosto;

import java.math.BigDecimal;

/**
 * Lo que el caso de uso sabe del movimiento y el kardex no: costo de entrada (por unidad del contenedor),
 * importe de la revalorización y copia del tercero.
 */
public record DatosValoracion(BigDecimal costoUnitario, BigDecimal revalorizacion, OrigenCosto origenCosto,
                              Long terceroId, String terceroNombre, String terceroPais, BigDecimal importe) {

    public DatosValoracion(BigDecimal costoUnitario, BigDecimal revalorizacion, OrigenCosto origenCosto,
                           Long terceroId, String terceroNombre, String terceroPais) {
        this(costoUnitario, revalorizacion, origenCosto, terceroId, terceroNombre, terceroPais, null);
    }

    private static final DatosValoracion NINGUNO = new DatosValoracion(null, null, null, null, null, null);

    /** Importe sin signo que mueve el cambio de unidad. */
    public static DatosValoracion importeFijo(BigDecimal importe) {
        return new DatosValoracion(null, null, null, null, null, null, importe);
    }

    public static DatosValoracion ninguno() {
        return NINGUNO;
    }

    /** Entrada cuyo importe fija el documento de origen: no se calcula como cantidad por unitario. */
    public DatosValoracion conImporte(BigDecimal importe) {
        return new DatosValoracion(costoUnitario, revalorizacion, origenCosto, terceroId, terceroNombre,
                terceroPais, importe);
    }

    public static DatosValoracion revalorizar(BigDecimal importe, OrigenCosto origen) {
        return new DatosValoracion(null, importe, origen, null, null, null);
    }

    public static DatosValoracion revalorizar(BigDecimal importe) {
        return new DatosValoracion(null, importe, null, null, null, null);
    }
}
