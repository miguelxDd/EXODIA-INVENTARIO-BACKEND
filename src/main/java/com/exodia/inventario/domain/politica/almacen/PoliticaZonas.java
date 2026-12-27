package com.exodia.inventario.domain.politica.almacen;

import com.exodia.inventario.domain.enums.TipoZona;
import java.util.Arrays;
import java.util.List;

public interface PoliticaZonas {

    /** Una ubicación sin zona se rige como GENERAL. */
    ReglaZona de(TipoZona zona);

    default List<TipoZona> sinDespacho() {
        return Arrays.stream(TipoZona.values()).filter(z -> !de(z).despacha()).toList();
    }
}
