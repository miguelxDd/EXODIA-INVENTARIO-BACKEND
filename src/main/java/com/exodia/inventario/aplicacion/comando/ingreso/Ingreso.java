package com.exodia.inventario.aplicacion.comando.ingreso;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;

public record Ingreso(Contenedor contenedor, Ubicacion origen, Ubicacion destino, String motivo) {
}
