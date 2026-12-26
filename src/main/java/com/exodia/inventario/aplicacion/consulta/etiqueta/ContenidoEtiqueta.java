package com.exodia.inventario.aplicacion.consulta.etiqueta;

import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.infraestructura.etiqueta.DisenoEtiqueta;

import java.util.List;

public record ContenidoEtiqueta(String tipo, Long id, String codigoBarras, String titulo, String subtitulo,
                                List<String> detalles) {

    public DisenoEtiqueta diseno(SimbologiaEtiqueta simbologia) {
        return new DisenoEtiqueta(titulo, subtitulo, codigoBarras, detalles, simbologia);
    }
}
