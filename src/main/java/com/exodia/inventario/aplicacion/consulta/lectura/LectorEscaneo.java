package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.codigos.exception.CodigoInvalidoException;
import com.exodia.codigos.exception.LecturaNoGs1Exception;
import com.exodia.codigos.gs1.Gtin;
import com.exodia.codigos.gs1.LectorGs1;
import com.exodia.codigos.gs1.LecturaGs1;
import com.exodia.codigos.gs1.Sscc;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.aplicacion.consulta.etiqueta.EnlaceQr;
import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** Fuera de la cadena de {@link ResolutorLectura}: esa decide si un código está libre sin llamar a Catálogo. */
@Component
@RequiredArgsConstructor
public class LectorEscaneo {

    private final EnlaceQr enlaces;
    private final EmpresaRepository empresas;
    private final ContenedorRepository contenedores;
    private final LoteRepository lotes;
    private final StockQueryService stock;
    private final ProductoAdapter productos;
    private final Rotulos rotulos;

    /** El código de un QR con enlace; un enlace de otra empresa no identifica nada en esta. */
    public Optional<String> enlazado(Long empresaId, String lectura) {
        return enlaces.codigoDe(lectura).filter(codigo -> {
            String empresa = UriComponentsBuilder.fromUriString(lectura.strip()).build().getQueryParams().getFirst("em");
            return empresa == null || empresas.findById(empresaId).map(Empresa::getCodigo)
                    .filter(UriUtils.decode(empresa, StandardCharsets.UTF_8)::equals).isPresent();
        });
    }

    public Optional<LecturaResponse> gs1(Long empresaId, String lectura) {
        if (lectura == null) {
            return Optional.empty();
        }
        String limpia = lectura.strip();
        if (limpia.length() == 18 && Sscc.valido(limpia)) {
            return contenedor(empresaId, limpia);
        }
        LecturaGs1 gs1;
        try {
            gs1 = new LectorGs1().leer(lectura);
        } catch (LecturaNoGs1Exception e) {
            return Optional.empty();
        } catch (CodigoInvalidoException e) {
            throw new OperacionInvalidaException("Lectura GS1 no valida: " + e.getMessage());
        }
        if (gs1.sscc().isPresent()) {
            return contenedor(empresaId, gs1.sscc().get());
        }
        return gs1.gtin().or(gs1::gtinContenido).flatMap(gtin -> producto(empresaId, Gtin.normalizar(gtin), gs1));
    }

    private Optional<LecturaResponse> contenedor(Long empresaId, String sscc) {
        return contenedores.findByEmpresaIdAndSscc(empresaId, sscc)
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .map(c -> respuesta(empresaId, c, sscc));
    }

    private LecturaResponse respuesta(Long empresaId, Contenedor c, String sscc) {
        return new LecturaResponse(TipoLectura.CONTENEDOR, c.getId(), c.getCodigoBarras(),
                descripcion(empresaId, c), c.getBodega().getId(), c.getProductoId(), sscc, null,
                null, c.getNumeroLote(), c.getFechaVencimiento(),
                stock.obtenerStockContenedorPorEmpresa(empresaId, c.getId()), null);
    }

    private String descripcion(Long empresaId, Contenedor c) {
        return rotulos.ficha(empresaId, c.getProductoId()).map(f -> "Contenedor del producto " + f)
                .orElse("Contenedor " + c.getCodigoBarras());
    }

    private Optional<LecturaResponse> producto(Long empresaId, String gtin14, LecturaGs1 gs1) {
        return productos.porCodigo(empresaId, gtin14).map(p -> {
            Optional<Lote> lote = gs1.lote().flatMap(numero ->
                    lotes.findByEmpresaIdAndNumeroLoteAndProductoId(empresaId, numero, p.productoId()));
            String descripcion = lote.map(l -> "Lote " + l.getNumeroLote())
                    .orElseGet(() -> p.sku() == null ? "Producto con GTIN " + gtin14 : p.sku() + " · " + p.nombre());
            BigDecimal cantidad = gs1.valor("37").or(() -> gs1.valor("30")).map(BigDecimal::new).orElse(null);
            return new LecturaResponse(lote.isPresent() ? TipoLectura.LOTE : TipoLectura.PRODUCTO,
                    lote.map(Lote::getId).orElse(p.productoId()), gtin14, descripcion, null, p.productoId(), null,
                    gtin14, p.presentacionId(), gs1.lote().orElse(null),
                    gs1.vencimiento().or(() -> lote.map(Lote::getFechaVencimiento)).orElse(null), cantidad,
                    gs1.serie().orElse(null));
        });
    }
}
