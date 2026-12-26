package com.exodia.inventario.aplicacion.comando.costeo;

import com.exodia.inventario.domain.enums.OrigenCosto;

import java.math.BigDecimal;

/**
 * Lo que el caso de uso sabe del movimiento y el kardex no: costo de entrada (por unidad del contenedor),
 * importe de la revalorización y copia del tercero.
 */
public record DatosValoracion(BigDecimal costoUnitario, BigDecimal revalorizacion, OrigenCosto origenCosto,
                              Long terceroId, String terceroNombre, String terceroPais) {

    private static final DatosValoracion NINGUNO = new DatosValoracion(null, null, null, null, null, null);

    public static DatosValoracion ninguno() {
        return NINGUNO;
    }

    public static DatosValoracion revalorizar(BigDecimal importe) {
        return new DatosValoracion(null, importe, null, null, null, null);
    }
}
