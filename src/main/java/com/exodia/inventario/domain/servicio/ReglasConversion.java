package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.vo.ReglaConversion;

import java.util.Optional;

public interface ReglasConversion {

    /** La regla activa que une las dos unidades: la del producto antes que la general y la directa antes que la inversa. */
    Optional<ReglaConversion> buscar(long empresaId, Long productoId, long unidadOrigenId, long unidadDestinoId);
}
