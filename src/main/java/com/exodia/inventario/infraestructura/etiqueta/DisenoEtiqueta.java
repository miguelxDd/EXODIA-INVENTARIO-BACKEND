package com.exodia.inventario.infraestructura.etiqueta;

import java.util.List;

public record DisenoEtiqueta(String titulo, String subtitulo, String codigo, List<String> detalles) {
}
