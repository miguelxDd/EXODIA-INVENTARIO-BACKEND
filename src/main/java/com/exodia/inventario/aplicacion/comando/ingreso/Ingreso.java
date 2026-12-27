package com.exodia.inventario.aplicacion.comando.ingreso;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;

/** Stock que entra a {@code destino}, sale de {@code origen} o ambas; lo que no aplica va nulo. */
public record Ingreso(Contenedor contenedor, Ubicacion origen, Ubicacion destino, String motivo) {
}
