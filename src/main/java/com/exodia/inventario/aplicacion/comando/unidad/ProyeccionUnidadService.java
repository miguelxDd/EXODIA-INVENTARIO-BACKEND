package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.vo.DatosUnidad;

public interface ProyeccionUnidadService {

    Unidad proyectar(Long empresaId, Long unidadId, DatosUnidad datos);
}
