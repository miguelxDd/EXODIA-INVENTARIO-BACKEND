package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;

/** Infraestructura con la que nace una bodega; declarar otro bean la sustituye. */
public interface InicializadorBodega {

    void inicializar(Bodega bodega);
}
