package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.enums.TipoNodo;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public class PoliticaJerarquiaPorDefecto implements PoliticaJerarquiaEstructura {

    private static final Set<TipoNodo> RAIZ = EnumSet.of(TipoNodo.ZONA, TipoNodo.PASILLO);
    private static final Map<TipoNodo, Set<TipoNodo>> HIJOS = new EnumMap<>(TipoNodo.class);

    static {
        HIJOS.put(TipoNodo.ZONA, EnumSet.of(TipoNodo.PASILLO, TipoNodo.ESTANTE));
        HIJOS.put(TipoNodo.PASILLO, EnumSet.of(TipoNodo.ESTANTE));
        HIJOS.put(TipoNodo.ESTANTE, EnumSet.of(TipoNodo.NIVEL));
        HIJOS.put(TipoNodo.NIVEL, EnumSet.noneOf(TipoNodo.class));
    }

    @Override
    public boolean permite(TipoNodo padre, TipoNodo hijo) {
        return hijo != null && (padre == null ? RAIZ : HIJOS.get(padre)).contains(hijo);
    }
}
