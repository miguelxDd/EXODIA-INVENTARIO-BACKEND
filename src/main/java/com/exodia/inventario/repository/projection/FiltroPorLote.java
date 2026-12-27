package com.exodia.inventario.repository.projection;

import com.exodia.inventario.domain.enums.EstadoVencimientoLote;

import java.util.Set;

public record FiltroPorLote(Set<Long> loteIds, Long productoId, Long bodegaId, String numeroLote,
                            EstadoVencimientoLote estado, int diasAviso, boolean incluirAgotados) {
}
