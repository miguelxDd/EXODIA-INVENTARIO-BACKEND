package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;

public interface AlcanceExistencias {

    TipoAlcance tipo();

    Alcance resolver(Long empresaId, Long id);
}
