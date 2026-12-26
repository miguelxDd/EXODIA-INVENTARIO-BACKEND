package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ArbolEstructura {

    private static final Comparator<NodoEstructura> ORDEN =
            Comparator.comparing(NodoEstructura::getOrden).thenComparing(NodoEstructura::getCodigo);

    private final Map<Long, NodoEstructura> porId = new HashMap<>();
    private final Map<Long, List<NodoEstructura>> hijos = new HashMap<>();
    private final List<NodoEstructura> raices = new ArrayList<>();

    public ArbolEstructura(List<NodoEstructura> nodos) {
        nodos.forEach(n -> porId.put(n.getId(), n));
        for (NodoEstructura nodo : nodos) {
            if (nodo.getPadre() == null || !porId.containsKey(nodo.getPadre().getId())) {
                raices.add(nodo);
            } else {
                hijos.computeIfAbsent(nodo.getPadre().getId(), k -> new ArrayList<>()).add(nodo);
            }
        }
        raices.sort(ORDEN);
        hijos.values().forEach(l -> l.sort(ORDEN));
    }

    public List<NodoEstructura> raices() {
        return raices;
    }

    public List<NodoEstructura> hijos(Long id) {
        return hijos.getOrDefault(id, List.of());
    }

    public NodoEstructura nodo(Long id) {
        return porId.get(id);
    }

    /** Identificadores del nodo y de todos sus descendientes. */
    public Set<Long> subarbol(Long id) {
        Set<Long> ids = new LinkedHashSet<>();
        recorrer(id, ids);
        return ids;
    }

    private void recorrer(Long id, Set<Long> ids) {
        ids.add(id);
        hijos(id).forEach(h -> recorrer(h.getId(), ids));
    }
}
