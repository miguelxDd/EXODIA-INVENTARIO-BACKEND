package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.codigos.FormatoImagen;
import com.exodia.inventario.aplicacion.consulta.EtiquetaInventarioService;
import com.exodia.inventario.aplicacion.consulta.ImagenEtiqueta;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.etiqueta.DisenoEtiqueta;
import com.exodia.inventario.infraestructura.etiqueta.RenderizadorEtiqueta;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.response.EtiquetaResponse;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EtiquetaInventarioServiceImpl implements EtiquetaInventarioService {

    private final ContenedorRepository contenedorRepository;
    private final UbicacionRepository ubicacionRepository;
    private final StockQueryService stockQueryService;
    private final List<RenderizadorEtiqueta> renderizadores;

    @Override
    public ImagenEtiqueta generarImagenContenedor(Long empresaId, Long contenedorId, FormatoImagen formato) {
        return imagen(generarEtiquetaContenedor(empresaId, contenedorId), formato);
    }

    @Override
    public ImagenEtiqueta generarImagenUbicacion(Long empresaId, Long ubicacionId, FormatoImagen formato) {
        return imagen(generarEtiquetaUbicacion(empresaId, ubicacionId), formato);
    }

    private ImagenEtiqueta imagen(EtiquetaResponse etiqueta, FormatoImagen formato) {
        byte[] contenido = renderizador(formato).renderizar(new DisenoEtiqueta(
                etiqueta.titulo(), etiqueta.subtitulo(), etiqueta.codigoBarras(), etiqueta.detalles()));
        return new ImagenEtiqueta(contenido, formato.mediaType());
    }

    private RenderizadorEtiqueta renderizador(FormatoImagen formato) {
        return renderizadores.stream().filter(r -> r.formato() == formato).findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("Formato de etiqueta no admitido: " + formato));
    }

    @Override
    public EtiquetaResponse generarEtiquetaContenedor(Long empresaId, Long contenedorId) {
        Contenedor contenedor = contenedorRepository.findById(contenedorId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", contenedorId));

        String codigoBarras = contenedor.getCodigoBarras();
        BigDecimal stock = stockQueryService.obtenerStockContenedorPorEmpresa(empresaId, contenedorId);

        List<String> detalles = new ArrayList<>();
        detalles.add("Producto: " + contenedor.getProductoId());
        detalles.add("Bodega: " + contenedor.getBodega().getCodigo());
        if (contenedor.getUbicacion() != null) {
            detalles.add("Ubicacion: " + contenedor.getUbicacion().getCodigo());
        }
        detalles.add("Unidad: " + contenedor.getUnidad().getAbreviatura());
        detalles.add("Stock: " + formatearDecimal(stock));
        if (contenedor.getNumeroLote() != null && !contenedor.getNumeroLote().isBlank()) {
            detalles.add("Lote: " + contenedor.getNumeroLote());
        }
        if (contenedor.getFechaVencimiento() != null) {
            detalles.add("Vence: " + contenedor.getFechaVencimiento());
        }

        return construirEtiqueta(
                "CONTENEDOR",
                contenedor.getId(),
                codigoBarras,
                codigoBarras,
                "Prod " + contenedor.getProductoId(),
                detalles);
    }

    @Override
    public EtiquetaResponse generarEtiquetaUbicacion(Long empresaId, Long ubicacionId) {
        Ubicacion ubicacion = ubicacionRepository.findById(ubicacionId)
                .filter(u -> u.getBodega().getEmpresa().getId().equals(empresaId))
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicacion", ubicacionId));

        String codigoBarras = ubicacion.getCodigoBarras() != null && !ubicacion.getCodigoBarras().isBlank()
                ? ubicacion.getCodigoBarras()
                : ubicacion.getCodigo();

        List<String> detalles = List.of(
                "Bodega: " + ubicacion.getBodega().getCodigo(),
                "Nombre: " + ubicacion.getNombre(),
                "Tipo: " + ubicacion.getTipoUbicacion().name());

        return construirEtiqueta(
                "UBICACION",
                ubicacion.getId(),
                codigoBarras,
                ubicacion.getCodigo(),
                ubicacion.getNombre(),
                detalles);
    }

    private EtiquetaResponse construirEtiqueta(String tipoEtiqueta,
                                               Long entidadId,
                                               String codigoBarras,
                                               String titulo,
                                               String subtitulo,
                                               List<String> detalles) {
        return new EtiquetaResponse(
                tipoEtiqueta,
                entidadId,
                codigoBarras,
                titulo,
                subtitulo,
                List.copyOf(detalles),
                construirZpl(titulo, subtitulo, codigoBarras, detalles),
                new String(renderizador(FormatoImagen.SVG).renderizar(
                        new DisenoEtiqueta(titulo, subtitulo, codigoBarras, detalles)), StandardCharsets.UTF_8));
    }

    private String construirZpl(String titulo,
                                String subtitulo,
                                String codigoBarras,
                                List<String> detalles) {
        StringBuilder zpl = new StringBuilder();
        zpl.append("^XA\n")
                .append("^PW800\n")
                .append("^LL600\n")
                .append("^CF0,34\n")
                .append("^FO40,30^FD").append(escapeZpl(titulo)).append("^FS\n")
                .append("^CF0,24\n")
                .append("^FO40,75^FD").append(escapeZpl(subtitulo)).append("^FS\n")
                .append("^BY2,3,90\n")
                .append("^FO40,120^BCN,100,Y,N,N\n")
                .append("^FD").append(escapeZpl(codigoBarras)).append("^FS\n");

        int y = 250;
        for (String detalle : detalles) {
            zpl.append("^FO40,").append(y).append("^FD")
                    .append(escapeZpl(detalle))
                    .append("^FS\n");
            y += 30;
        }

        zpl.append("^XZ");
        return zpl.toString();
    }

    private String escapeZpl(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replace("^", " ").replace("~", " ");
    }

    private String formatearDecimal(BigDecimal valor) {
        if (valor == null) {
            return "0";
        }
        return valor.stripTrailingZeros().toPlainString();
    }
}
