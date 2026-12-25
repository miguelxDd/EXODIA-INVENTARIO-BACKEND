package com.exodia.inventario.infraestructura.etiqueta;

import com.exodia.codigos.FormatoImagen;
import com.exodia.codigos.GeneradorCodigos;
import com.exodia.codigos.Simbologia;
import com.exodia.codigos.SolicitudCodigo;
import com.exodia.codigos.exception.CodigoInvalidoException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class RenderizadorEtiquetaPng implements RenderizadorEtiqueta {

    private static final int ANCHO = 600;

    private final GeneradorCodigos generador;

    @Override
    public FormatoImagen formato() {
        return FormatoImagen.PNG;
    }

    @Override
    public byte[] renderizar(DisenoEtiqueta diseno) {
        byte[] codigo = generarCodigo(diseno.codigo());
        try {
            return componer(diseno, ImageIO.read(new ByteArrayInputStream(codigo)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InternalError | NoClassDefFoundError | UnsatisfiedLinkError e) {
            log.warn("Sin fuentes disponibles para la etiqueta; se entrega solo el codigo de barras: {}", e.toString());
            return codigo;
        }
    }

    private byte[] componer(DisenoEtiqueta diseno, BufferedImage codigo) throws IOException {
        int alto = 190 + codigo.getHeight() + diseno.detalles().size() * 24;
        BufferedImage lienzo = new BufferedImage(ANCHO, alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = lienzo.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, ANCHO, alto);
            g.setColor(Color.BLACK);
            g.drawRect(1, 1, ANCHO - 3, alto - 3);
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 24));
            g.drawString(diseno.titulo() == null ? "" : diseno.titulo(), 24, 42);
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 18));
            g.drawString(diseno.subtitulo() == null ? "" : diseno.subtitulo(), 24, 72);
            int xCodigo = (ANCHO - codigo.getWidth()) / 2;
            g.drawImage(codigo, xCodigo, 90, null);
            int yTexto = 90 + codigo.getHeight() + 28;
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 20));
            FontMetrics metricas = g.getFontMetrics();
            g.drawString(diseno.codigo(), (ANCHO - metricas.stringWidth(diseno.codigo())) / 2, yTexto);
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 16));
            int y = yTexto + 34;
            for (String detalle : diseno.detalles()) {
                g.drawString(detalle, 24, y);
                y += 24;
            }
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(lienzo, "png", salida);
        return salida.toByteArray();
    }

    private byte[] generarCodigo(String valor) {
        try {
            return generador.generar(SolicitudCodigo.de(valor, Simbologia.CODE_128), FormatoImagen.PNG).contenido();
        } catch (CodigoInvalidoException e) {
            throw new OperacionInvalidaException("Codigo no imprimible como CODE_128: " + e.getMessage());
        }
    }
}
