package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class RutaEstructura {

    private RutaEstructura() {
    }

    public static List<NodoEstructura> cadena(NodoEstructura nodo) {
        List<NodoEstructura> cadena = new ArrayList<>();
        for (NodoEstructura actual = nodo; actual != null; actual = actual.getPadre()) {
            cadena.add(actual);
        }
        Collections.reverse(cadena);
        return cadena;
    }

    public static String tramo(NodoEstructura nodo) {
        return nodo.getTipo().getEtiqueta() + " " + nodo.getSegmento();
    }

    public static String legible(NodoEstructura nodo) {
        List<String> tramos = new ArrayList<>();
        tramos.add(nodo.getBodega().getNombre());
        cadena(nodo).forEach(n -> tramos.add(tramo(n)));
        return String.join(" · ", tramos);
    }
}
