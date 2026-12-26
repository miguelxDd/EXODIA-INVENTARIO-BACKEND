package com.exodia.inventario.infraestructura.etiqueta;

import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;

import java.util.List;

public record DisenoEtiqueta(String titulo, String subtitulo, String codigo, List<String> detalles,
                             SimbologiaEtiqueta simbologia) {

    public DisenoEtiqueta(String titulo, String subtitulo, String codigo, List<String> detalles) {
        this(titulo, subtitulo, codigo, detalles, SimbologiaEtiqueta.CODE_128);
    }

    public DisenoEtiqueta {
        simbologia = SimbologiaEtiqueta.oPorDefecto(simbologia);
    }
}
