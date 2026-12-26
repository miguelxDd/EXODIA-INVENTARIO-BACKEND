package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;

/** Traduce un tipo de alcance a su ficha, su filtro de contenedores y sus hijos. */
public interface AlcanceExistencias {

    TipoAlcance tipo();

    Alcance resolver(Long empresaId, Long id);
}
