package com.exodia.inventario.aplicacion.consulta.etiqueta;

import com.exodia.inventario.domain.enums.TipoAlcance;

public interface FuenteEtiqueta {

    TipoAlcance tipo();

    ContenidoEtiqueta contenido(Long empresaId, Long id);
}
