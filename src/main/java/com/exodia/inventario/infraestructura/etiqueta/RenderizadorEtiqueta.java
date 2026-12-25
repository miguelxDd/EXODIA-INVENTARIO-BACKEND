package com.exodia.inventario.infraestructura.etiqueta;

import com.exodia.codigos.FormatoImagen;

public interface RenderizadorEtiqueta {

    FormatoImagen formato();

    byte[] renderizar(DisenoEtiqueta diseno);
}
