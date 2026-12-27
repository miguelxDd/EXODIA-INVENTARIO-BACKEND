package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.exception.OperacionInvalidaException;

public final class SugerenciaUbicacion {

    private static final int MAXIMO = 50;

    private SugerenciaUbicacion() {
    }

    /** El código indicado o, sin él, el del nodo seguido de la posición. */
    public static String codigo(String indicado, NodoEstructura nodo, String posicion) {
        String codigo = indicado != null && !indicado.isBlank() ? indicado.strip() : null;
        if (codigo == null) {
            if (nodo == null || posicion == null || posicion.isBlank()) {
                throw new OperacionInvalidaException("Indica el codigo o el nodo y la posicion de la ubicacion");
            }
            codigo = nodo.getCodigo() + "-" + posicion.strip();
        }
        if (codigo.length() > MAXIMO) {
            throw new OperacionInvalidaException("El codigo " + codigo + " supera " + MAXIMO
                    + " caracteres; indica uno mas corto");
        }
        return codigo;
    }
}
