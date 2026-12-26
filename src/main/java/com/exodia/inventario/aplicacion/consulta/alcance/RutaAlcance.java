package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.servicio.RutaEstructura;

import java.util.ArrayList;
import java.util.List;

/** Camino desde la bodega hasta el elemento, sin incluirlo. */
final class RutaAlcance {

    private RutaAlcance() {
    }

    static List<Alcance.Tramo> hasta(NodoEstructura nodo) {
        var cadena = new ArrayList<>(deNodo(nodo.getBodega(), nodo));
        cadena.removeLast();
        return cadena;
    }

    static List<Alcance.Tramo> hasta(Ubicacion ubicacion) {
        return ubicacion.getNodo() == null
                ? List.of(tramo(ubicacion.getBodega()))
                : deNodo(ubicacion.getBodega(), ubicacion.getNodo());
    }

    private static List<Alcance.Tramo> deNodo(Bodega bodega, NodoEstructura nodo) {
        var ruta = new ArrayList<Alcance.Tramo>();
        ruta.add(tramo(bodega));
        RutaEstructura.cadena(nodo).forEach(n -> ruta.add(new Alcance.Tramo(
                TipoAlcance.valueOf(n.getTipo().name()), n.getId(), n.getCodigo(), n.getNombre())));
        return ruta;
    }

    static Alcance.Tramo tramo(Bodega bodega) {
        return new Alcance.Tramo(TipoAlcance.BODEGA, bodega.getId(), bodega.getCodigo(), bodega.getNombre());
    }

    static Alcance.Tramo tramo(Ubicacion ubicacion) {
        return new Alcance.Tramo(TipoAlcance.UBICACION, ubicacion.getId(), ubicacion.getCodigo(), ubicacion.getNombre());
    }
}
