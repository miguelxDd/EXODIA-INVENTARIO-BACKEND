package com.exodia.inventario.infraestructura.etiqueta;

import com.exodia.codigos.FormatoImagen;
import com.exodia.codigos.etiqueta.ComponedorEtiquetas;
import com.exodia.codigos.etiqueta.Etiqueta;
import com.exodia.codigos.etiqueta.Recuadro;
import com.exodia.codigos.exception.CodigoInvalidoException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
public class ImpresorEtiquetas {

    private static final double GROSOR_MARCO_MM = 0.3;

    private final ComponedorEtiquetas componedor;

    public String zpl(Etiqueta etiqueta) {
        return new String(imprimir(() -> componedor.generar(etiqueta, FormatoImagen.ZPL)), StandardCharsets.US_ASCII);
    }

    /** Varias etiquetas en un solo envío a la impresora. */
    public String zpl(List<Etiqueta> etiquetas) {
        return imprimir(() -> componedor.generarZpl(etiquetas));
    }

    /** SVG y PNG llevan un marco que marca el borde de la etiqueta en pantalla; la impresora no lo necesita. */
    public byte[] imagen(Etiqueta etiqueta, FormatoImagen formato) {
        Etiqueta conMarco = formato == FormatoImagen.ZPL ? etiqueta : etiqueta.con(new Recuadro(0, 0,
                etiqueta.anchoMm(), etiqueta.altoMm(), GROSOR_MARCO_MM));
        return imprimir(() -> componedor.generar(conMarco, formato));
    }

    private static <T> T imprimir(Supplier<T> impresion) {
        try {
            return impresion.get();
        } catch (CodigoInvalidoException e) {
            throw new OperacionInvalidaException("Código no imprimible: " + e.getMessage());
        }
    }
}
