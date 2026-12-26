package com.exodia.inventario.infraestructura.etiqueta;

import com.exodia.codigos.FormatoImagen;
import com.exodia.codigos.GeneradorCodigos;
import com.exodia.codigos.SolicitudCodigo;
import com.exodia.codigos.exception.CodigoInvalidoException;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.exception.OperacionInvalidaException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class RenderizadorEtiquetaSvg implements RenderizadorEtiqueta {

    private static final Pattern SVG_CODIGO =
            Pattern.compile("(?s)<svg[^>]*?width=\"(\\d+)\" height=\"(\\d+)\"[^>]*>(.*)</svg>");
    private static final int ANCHO = 600;
    private static final int ALTO_CODIGO_LINEAL = 110;
    private static final int ALTO_CODIGO_QR = 210;

    private final GeneradorCodigos generador;

    @Override
    public FormatoImagen formato() {
        return FormatoImagen.SVG;
    }

    @Override
    public byte[] renderizar(DisenoEtiqueta diseno) {
        Matcher codigo = SVG_CODIGO.matcher(generarCodigo(diseno));
        if (!codigo.find()) {
            throw new IllegalStateException("La biblioteca de codigos devolvio un SVG inesperado");
        }
        int altoCodigo = diseno.simbologia() == SimbologiaEtiqueta.QR ? ALTO_CODIGO_QR : ALTO_CODIGO_LINEAL;
        int yTexto = 115 + altoCodigo;
        int alto = yTexto + 25 + diseno.detalles().size() * 24;
        StringBuilder svg = new StringBuilder();
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(ANCHO).append("\" height=\"")
                .append(alto).append("\" viewBox=\"0 0 ").append(ANCHO).append(' ').append(alto).append("\">")
                .append("<rect x=\"1\" y=\"1\" width=\"").append(ANCHO - 2).append("\" height=\"").append(alto - 2)
                .append("\" fill=\"#ffffff\" stroke=\"#1f2937\" stroke-width=\"2\"/>")
                .append(texto(24, 42, 28, "700", diseno.titulo()))
                .append(texto(24, 72, 18, "400", diseno.subtitulo()))
                .append("<svg x=\"24\" y=\"90\" width=\"552\" height=\"").append(altoCodigo)
                .append("\" viewBox=\"0 0 ").append(codigo.group(1)).append(' ').append(codigo.group(2))
                .append("\" preserveAspectRatio=\"xMidYMid meet\" shape-rendering=\"crispEdges\">")
                .append(codigo.group(3)).append("</svg>")
                .append("<text x=\"300\" y=\"")
                .append(yTexto).append("\" text-anchor=\"middle\" font-family=\"monospace\" font-size=\"24\" font-weight=\"700\" letter-spacing=\"2\">")
                .append(escapar(diseno.codigo())).append("</text>");
        int y = yTexto + 30;
        for (String detalle : diseno.detalles()) {
            svg.append(texto(24, y, 16, "400", detalle));
            y += 24;
        }
        return svg.append("</svg>").toString().getBytes(StandardCharsets.UTF_8);
    }

    private String generarCodigo(DisenoEtiqueta diseno) {
        try {
            return new String(generador.generar(SolicitudCodigo.de(diseno.codigo(), diseno.simbologia().getBiblioteca()),
                    FormatoImagen.SVG).contenido(), StandardCharsets.UTF_8);
        } catch (CodigoInvalidoException e) {
            throw new OperacionInvalidaException("Codigo no imprimible como " + diseno.simbologia() + ": " + e.getMessage());
        }
    }

    private String texto(int x, int y, int tamanio, String peso, String valor) {
        return "<text x=\"" + x + "\" y=\"" + y + "\" font-family=\"monospace\" font-size=\"" + tamanio
                + "\" font-weight=\"" + peso + "\">" + escapar(valor) + "</text>";
    }

    private String escapar(String valor) {
        if (valor == null) return "";
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
