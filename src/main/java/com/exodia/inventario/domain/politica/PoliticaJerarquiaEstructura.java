package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.enums.TipoNodo;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

public interface PoliticaJerarquiaEstructura {

    /** {@code padre} nulo significa la raíz de la bodega. */
    boolean permite(TipoNodo padre, TipoNodo hijo);

    default Set<TipoNodo> hijosPermitidos(TipoNodo padre) {
        Set<TipoNodo> permitidos = EnumSet.noneOf(TipoNodo.class);
        Arrays.stream(TipoNodo.values()).filter(t -> permite(padre, t)).forEach(permitidos::add);
        return permitidos;
    }
}
