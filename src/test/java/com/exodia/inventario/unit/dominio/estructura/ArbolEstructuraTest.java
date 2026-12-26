package com.exodia.inventario.unit.dominio.estructura;

import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.servicio.ArbolEstructura;
import com.exodia.inventario.domain.servicio.RutaEstructura;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("unit")
class ArbolEstructuraTest {

    private static NodoEstructura nodo(long id, NodoEstructura padre, TipoNodo tipo, String segmento, int orden) {
        NodoEstructura n = NodoEstructura.builder().padre(padre).tipo(tipo).segmento(segmento)
                .codigo(padre == null ? segmento : padre.getCodigo() + "-" + segmento).nombre(segmento).orden(orden)
                .bodega(Bodega.builder().codigo("B1").nombre("Central").build()).build();
        n.setId(id);
        return n;
    }

    @Test
    void ordenaHermanosPorOrdenYCodigoYCalculaSubarbol() {
        NodoEstructura z1 = nodo(1, null, TipoNodo.ZONA, "Z01", 0);
        NodoEstructura p2 = nodo(2, z1, TipoNodo.PASILLO, "P02", 1);
        NodoEstructura p1 = nodo(3, z1, TipoNodo.PASILLO, "P01", 1);
        NodoEstructura p0 = nodo(4, z1, TipoNodo.PASILLO, "P09", 0);
        NodoEstructura e = nodo(5, p1, TipoNodo.ESTANTE, "E01", 0);
        ArbolEstructura arbol = new ArbolEstructura(List.of(e, p2, z1, p0, p1));

        assertEquals(List.of(z1), arbol.raices());
        assertEquals(List.of(p0, p1, p2), arbol.hijos(1L));
        assertEquals(Set.of(1L, 2L, 3L, 4L, 5L), arbol.subarbol(1L));
        assertEquals(Set.of(3L, 5L), arbol.subarbol(3L));
    }

    @Test
    void unNodoConPadreFueraDeLaListaEsRaiz() {
        NodoEstructura z = nodo(1, null, TipoNodo.ZONA, "Z01", 0);
        NodoEstructura p = nodo(2, z, TipoNodo.PASILLO, "P01", 0);
        assertEquals(List.of(p), new ArbolEstructura(List.of(p)).raices());
    }

    @Test
    void rutaLegibleYCadenaVanDeLaRaizAlNodo() {
        NodoEstructura z = nodo(1, null, TipoNodo.ZONA, "Z01", 0);
        NodoEstructura p = nodo(2, z, TipoNodo.PASILLO, "P03", 0);
        assertEquals(List.of(z, p), RutaEstructura.cadena(p));
        assertEquals("Central · Zona Z01 · Pasillo P03", RutaEstructura.legible(p));
    }
}
