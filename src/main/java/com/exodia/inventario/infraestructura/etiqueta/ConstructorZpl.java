package com.exodia.inventario.infraestructura.etiqueta;

import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.exception.OperacionInvalidaException;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;

@Component
public class ConstructorZpl {

    private final List<BloqueZpl> bloques;

    public ConstructorZpl(List<BloqueZpl> bloques) {
        this.bloques = bloques;
    }

    public String construir(DisenoEtiqueta diseno) {
        BloqueZpl bloque = bloque(diseno.simbologia());
        int yCodigo = 120;
        int yDetalle = yCodigo + bloque.alto() + 10;
        StringBuilder zpl = new StringBuilder();
        zpl.append("^XA\n^PW800\n^LL").append(yDetalle + diseno.detalles().size() * 30 + 30).append('\n')
                .append("^CF0,50\n^FO40,25^FD").append(escapar(diseno.titulo())).append("^FS\n")
                .append("^CF0,26\n^FO40,82^FD").append(escapar(diseno.subtitulo())).append("^FS\n")
                .append(bloque.bloque(40, yCodigo, escapar(diseno.codigo())))
                .append("^CF0,24\n");
        int y = yDetalle;
        for (String detalle : diseno.detalles()) {
            zpl.append("^FO40,").append(y).append("^FD").append(escapar(detalle)).append("^FS\n");
            y += 30;
        }
        return zpl.append("^XZ").toString();
    }

    public String construirLote(List<DisenoEtiqueta> disenos) {
        return String.join("\n", disenos.stream().map(this::construir).toList());
    }

    private BloqueZpl bloque(SimbologiaEtiqueta simbologia) {
        return bloques.stream().filter(b -> b.simbologia() == simbologia).findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("Simbologia no admitida en ZPL: " + simbologia));
    }

    private String escapar(String valor) {
        if (valor == null) {
            return "";
        }
        String sinAcentos = Normalizer.normalize(valor, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinAcentos.replace("^", " ").replace("~", " ").replaceAll("[^\\x20-\\x7E]", "?");
    }
}
