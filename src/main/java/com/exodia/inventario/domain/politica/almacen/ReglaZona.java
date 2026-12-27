package com.exodia.inventario.domain.politica.almacen;

import com.exodia.inventario.domain.enums.TipoZona;

/** Menor prioridad sale antes. {@code motivoFijo} es la razón por la que no se puede desactivar. */
public record ReglaZona(TipoZona tipo, String nombre, boolean despacha, boolean reserva, boolean exigeMotivo,
                        int prioridad, String efecto, String motivoFijo) {
}
