package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.interfaz.dto.response.EtiquetasBodegaResponse;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.util.function.Supplier;
import com.exodia.codigos.FormatoImagen;
import com.exodia.inventario.aplicacion.consulta.EtiquetaInventarioService;
import com.exodia.inventario.aplicacion.consulta.ImagenEtiqueta;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.aplicacion.consulta.etiqueta.ContenidoEtiqueta;
import com.exodia.inventario.aplicacion.consulta.etiqueta.FuenteEtiqueta;
import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.servicio.ArbolEstructura;
import com.exodia.inventario.domain.servicio.RutaEstructura;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.interfaz.dto.request.EtiquetaLoteRequest;
import com.exodia.inventario.interfaz.dto.response.EtiquetaResponse;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.exodia.codigos.etiqueta.Etiqueta;
import com.exodia.inventario.aplicacion.consulta.etiqueta.CompositorEtiquetas;
import com.exodia.inventario.domain.enums.PlantillaGs1;
import com.exodia.inventario.infraestructura.etiqueta.ImpresorEtiquetas;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.exodia.inventario.util.InventarioConstantes.MAX_ETIQUETAS_LOTE;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EtiquetaInventarioServiceImpl implements EtiquetaInventarioService {

    private static final int BLOQUE = 100;


    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final ContenedorRepository contenedorRepository;
    private final com.exodia.inventario.repository.recepcion.RecepcionRepository recepcionRepository;
    private final UbicacionRepository ubicacionRepository;
    private final StockQueryService stockQueryService;
    private final NodoEstructuraRepository nodoRepository;
    private final CompositorEtiquetas compositor;
    private final ImpresorEtiquetas impresor;
    private final List<FuenteEtiqueta> fuentes;
    private final ProductoAdapter productos;
    private final com.exodia.inventario.repository.catalogo.BodegaRepository bodegaRepository;

    @Override
    public ImagenEtiqueta generarImagenContenedor(Long empresaId, Long contenedorId, FormatoImagen formato,
                                                  SimbologiaEtiqueta simbologia, PlantillaGs1 plantilla) {
        return imagen(empresaId, contenidoContenedor(empresaId, contenedorId), formato, simbologia, plantilla);
    }

    @Override
    public ImagenEtiqueta generarImagenUbicacion(Long empresaId, Long ubicacionId, FormatoImagen formato,
                                                 SimbologiaEtiqueta simbologia) {
        return imagen(empresaId, contenidoUbicacion(buscarUbicacion(empresaId, ubicacionId)), formato, simbologia, null);
    }

    @Override
    public ImagenEtiqueta generarImagenNodo(Long empresaId, Long nodoId, FormatoImagen formato,
                                            SimbologiaEtiqueta simbologia) {
        return imagen(empresaId, contenidoNodo(buscarNodo(empresaId, nodoId)), formato, simbologia, null);
    }

    @Override
    public EtiquetaResponse generarEtiquetaContenedor(Long empresaId, Long contenedorId, SimbologiaEtiqueta simbologia,
                                                      PlantillaGs1 plantilla) {
        return respuesta(empresaId, contenidoContenedor(empresaId, contenedorId), simbologia, plantilla);
    }

    @Override
    public EtiquetaResponse generarEtiquetaUbicacion(Long empresaId, Long ubicacionId, SimbologiaEtiqueta simbologia) {
        return respuesta(empresaId, contenidoUbicacion(buscarUbicacion(empresaId, ubicacionId)), simbologia, null);
    }

    @Override
    public EtiquetaResponse generarEtiquetaNodo(Long empresaId, Long nodoId, SimbologiaEtiqueta simbologia) {
        return respuesta(empresaId, contenidoNodo(buscarNodo(empresaId, nodoId)), simbologia, null);
    }

    @Override
    public ImagenEtiqueta generarImagen(Long empresaId, TipoAlcance tipo, Long id, FormatoImagen formato,
                                        SimbologiaEtiqueta simbologia, PlantillaGs1 plantilla) {
        exigirAlcance(empresaId, tipo, id);
        return imagen(empresaId, fuente(tipo).contenido(empresaId, id), formato, simbologia, plantilla);
    }

    @Override
    public EtiquetaResponse generarEtiqueta(Long empresaId, TipoAlcance tipo, Long id, SimbologiaEtiqueta simbologia,
                                            PlantillaGs1 plantilla) {
        exigirAlcance(empresaId, tipo, id);
        return respuesta(empresaId, fuente(tipo).contenido(empresaId, id), simbologia, plantilla);
    }

    private void exigirAlcance(Long empresaId, TipoAlcance tipo, Long id) {
        if (tipo == TipoAlcance.BODEGA) alcanceBodegas.exigir(empresaId, RecursoBodega.BODEGA, id);
        if (tipo == TipoAlcance.LOTE) alcanceBodegas.exigir(empresaId, RecursoBodega.LOTE, id);
    }

    private FuenteEtiqueta fuente(TipoAlcance tipo) {
        return fuentes.stream().filter(f -> f.tipo() == tipo).findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("No hay etiqueta para " + tipo));
    }

    @Override
    public String generarLoteZpl(Long empresaId, EtiquetaLoteRequest request) {
        Set<Long> nodoIds = new LinkedHashSet<>(request.nodoIds() == null ? List.of() : request.nodoIds());
        Set<Long> ubicacionIds = new LinkedHashSet<>(request.ubicacionIds() == null ? List.of() : request.ubicacionIds());
        Set<Long> contenedorIds = new LinkedHashSet<>(
                request.contenedorIds() == null ? List.of() : request.contenedorIds());
        if (request.recepcionId() != null) {
            recepcionRepository.findById(request.recepcionId())
                    .filter(r -> r.getEmpresa().getId().equals(empresaId))
                    .orElseThrow(() -> new EntidadNoEncontradaException("Recepción", request.recepcionId()))
                    .getLineas().forEach(l -> contenedorIds.add(l.getContenedor().getId()));
        }
        if (nodoIds.size() + ubicacionIds.size() + contenedorIds.size() > MAX_ETIQUETAS_LOTE) {
            throw topeSuperado();
        }
        List<NodoEstructura> nodos = new ArrayList<>(nodosPorId(empresaId, nodoIds));
        List<Ubicacion> ubicaciones = new ArrayList<>(ubicacionesPorId(empresaId, ubicacionIds));
        if (request.raizNodoId() != null) {
            agregarSubarbol(empresaId, request, nodos, ubicaciones);
        }
        nodos = new ArrayList<>(new LinkedHashSet<>(nodos));
        ubicaciones = new ArrayList<>(new LinkedHashSet<>(ubicaciones));
        int total = nodos.size() + ubicaciones.size() + contenedorIds.size();
        if (total == 0) {
            throw new OperacionInvalidaException("Indica nodos, ubicaciones, contenedores, una recepción o un nodo raíz");
        }
        if (total > MAX_ETIQUETAS_LOTE) {
            throw topeSuperado();
        }
        var sesion = compositor.sesion(empresaId, request.simbologia(), null);
        List<Etiqueta> etiquetas = new ArrayList<>(total);
        nodos.stream().map(this::contenidoNodo).forEach(c -> etiquetas.add(sesion.componer(c).etiqueta()));
        ubicaciones.stream().map(this::contenidoUbicacion).forEach(c -> etiquetas.add(sesion.componer(c).etiqueta()));
        List<Contenedor> contenedores = contenedorIds.stream().map(id -> buscarContenedor(empresaId, id)).toList();
        var fichas = fichas(empresaId, contenedores);
        contenedores.forEach(c -> etiquetas.add(sesion.componer(contenidoContenedor(empresaId, c, fichas)).etiqueta()));
        return impresor.zpl(etiquetas);
    }

    @Override
    public EtiquetasBodegaResponse resumenBodega(Long empresaId, Long bodegaId) {
        exigirBodega(empresaId, bodegaId);
        int nodos = nodosDeBodega(empresaId, bodegaId).size();
        int ubicaciones = ubicacionRepository.findByBodegaIdAndActivoTrue(bodegaId).size();
        return new EtiquetasBodegaResponse(bodegaId, nodos, ubicaciones, nodos + ubicaciones);
    }

    @Override
    public void escribirBodegaZpl(Long empresaId, Long bodegaId, SimbologiaEtiqueta simbologia, boolean incluirNodos,
                                  boolean incluirUbicaciones, Supplier<Writer> salida) {
        exigirBodega(empresaId, bodegaId);
        var sesion = compositor.sesion(empresaId, simbologia, null);
        List<Etiqueta> etiquetas = new ArrayList<>();
        if (incluirNodos) {
            nodosDeBodega(empresaId, bodegaId)
                    .forEach(n -> etiquetas.add(sesion.componer(contenidoNodo(n)).etiqueta()));
        }
        if (incluirUbicaciones) {
            ubicacionRepository.findByBodegaIdAndActivoTrue(bodegaId).stream()
                    .sorted(Comparator.comparing(Ubicacion::getCodigo))
                    .forEach(u -> etiquetas.add(sesion.componer(contenidoUbicacion(u)).etiqueta()));
        }
        if (etiquetas.isEmpty()) {
            throw new OperacionInvalidaException("La bodega no tiene nada que etiquetar");
        }
        // Se compone todo antes de escribir para que un código no imprimible no deje el archivo a medias.
        Writer escritor = salida.get();
        try {
            for (int i = 0; i < etiquetas.size(); i += BLOQUE) {
                escritor.write(impresor.zpl(etiquetas.subList(i, Math.min(i + BLOQUE, etiquetas.size()))));
                escritor.flush();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void exigirBodega(Long empresaId, Long bodegaId) {
        bodegaRepository.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
    }

    private List<NodoEstructura> nodosDeBodega(Long empresaId, Long bodegaId) {
        return nodoRepository.findByEmpresaIdAndBodegaIdAndActivoTrue(empresaId, bodegaId).stream()
                .sorted(Comparator.comparing(NodoEstructura::getCodigo)).toList();
    }

    private OperacionInvalidaException topeSuperado() {
        return new OperacionInvalidaException("El lote supera el tope de " + MAX_ETIQUETAS_LOTE
                + " etiquetas por llamada; dividelo");
    }

    private void agregarSubarbol(Long empresaId, EtiquetaLoteRequest request, List<NodoEstructura> nodos,
                                 List<Ubicacion> ubicaciones) {
        NodoEstructura raiz = buscarNodo(empresaId, request.raizNodoId());
        ArbolEstructura arbol = new ArbolEstructura(
                nodoRepository.findByEmpresaIdAndBodegaIdAndActivoTrue(empresaId, raiz.getBodega().getId()));
        Set<Long> ids = arbol.subarbol(raiz.getId());
        if (!Boolean.FALSE.equals(request.incluirNodos())) {
            ids.stream().map(arbol::nodo).filter(java.util.Objects::nonNull)
                    .sorted(Comparator.comparing(NodoEstructura::getCodigo)).forEach(nodos::add);
        }
        if (!Boolean.FALSE.equals(request.incluirUbicaciones())) {
            ubicaciones.addAll(ubicacionRepository.findByNodoIdInAndActivoTrueOrderByCodigo(ids));
        }
    }

    private List<NodoEstructura> nodosPorId(Long empresaId, Set<Long> ids) {
        if (ids.isEmpty()) return List.of();
        List<NodoEstructura> encontrados = nodoRepository.findByEmpresaIdAndIdIn(empresaId, ids);
        ids.stream().filter(id -> encontrados.stream().noneMatch(n -> n.getId().equals(id)))
                .findFirst().ifPresent(id -> {
                    throw new EntidadNoEncontradaException("Nodo de estructura", id);
                });
        return encontrados.stream().filter(n -> Boolean.TRUE.equals(n.getActivo())).toList();
    }

    private List<Ubicacion> ubicacionesPorId(Long empresaId, Set<Long> ids) {
        return ids.stream().map(id -> buscarUbicacion(empresaId, id)).toList();
    }

    private ImagenEtiqueta imagen(Long empresaId, ContenidoEtiqueta contenido, FormatoImagen formato,
                                  SimbologiaEtiqueta simbologia, PlantillaGs1 plantilla) {
        var compuesta = compositor.sesion(empresaId, simbologia, plantilla).componer(contenido);
        return new ImagenEtiqueta(impresor.imagen(compuesta.etiqueta(), formato), formato.mediaType());
    }

    private EtiquetaResponse respuesta(Long empresaId, ContenidoEtiqueta contenido, SimbologiaEtiqueta simbologia,
                                       PlantillaGs1 plantilla) {
        var compuesta = compositor.sesion(empresaId, simbologia, plantilla).componer(contenido);
        var logistica = contenido.trazable() == null ? null : contenido.trazable().logistica();
        return new EtiquetaResponse(contenido.tipo(), contenido.id(), contenido.codigoBarras(), contenido.titulo(),
                contenido.subtitulo(), List.copyOf(contenido.detalles()), impresor.zpl(compuesta.etiqueta()),
                new String(impresor.imagen(compuesta.etiqueta(), FormatoImagen.SVG), StandardCharsets.UTF_8),
                compuesta.simbologia().name(), compuesta.valorCodificado(),
                logistica == null ? null : logistica.sscc(), plantilla == null ? null : plantilla.parametro());
    }

    private ContenidoEtiqueta contenidoContenedor(Long empresaId, Long contenedorId) {
        Contenedor contenedor = buscarContenedor(empresaId, contenedorId);
        return contenidoContenedor(empresaId, contenedor, fichas(empresaId, List.of(contenedor)));
    }

    private Contenedor buscarContenedor(Long empresaId, Long contenedorId) {
        return contenedorRepository.findById(contenedorId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", contenedorId));
    }

    private Map<Long, ProductoAdapter.Ficha> fichas(Long empresaId, List<Contenedor> contenedores) {
        if (contenedores.isEmpty()) return Map.of();
        return productos.describir(empresaId,
                contenedores.stream().map(Contenedor::getProductoId).collect(Collectors.toSet()));
    }

    private ContenidoEtiqueta contenidoContenedor(Long empresaId, Contenedor contenedor,
                                                  Map<Long, ProductoAdapter.Ficha> fichas) {
        String codigoBarras = contenedor.getCodigoBarras();
        BigDecimal stock = stockQueryService.obtenerStockContenedorPorEmpresa(empresaId, contenedor.getId());

        List<String> detalles = new ArrayList<>();
        var ficha = fichas.get(contenedor.getProductoId());
        String producto = ficha == null ? "" : ficha.sku() + " - " + ficha.nombre();
        if (ficha != null) {
            detalles.add("Producto: " + producto);
        }
        detalles.add("Bodega: " + contenedor.getBodega().getCodigo());
        if (contenedor.getUbicacion() != null) {
            detalles.add("Ubicación: " + contenedor.getUbicacion().getCodigo());
        }
        detalles.add("Unidad: " + contenedor.getUnidad().getNombre());
        detalles.add("Stock: " + formatearDecimal(stock));
        if (contenedor.getNumeroLote() != null && !contenedor.getNumeroLote().isBlank()) {
            detalles.add("Lote: " + contenedor.getNumeroLote());
        }
        if (contenedor.getFechaVencimiento() != null) {
            detalles.add("Vence: " + contenedor.getFechaVencimiento());
        }
        var destino = contenedor.getBodega().getNombre()
                + (contenedor.getUbicacion() == null ? "" : " - " + contenedor.getUbicacion().getCodigo());
        var trazable = new ContenidoEtiqueta.Trazable(contenedor.getProductoId(), producto, contenedor.getNumeroLote(),
                contenedor.getFechaVencimiento(), new ContenidoEtiqueta.Logistica(contenedor.getSscc(), stock,
                contenedor.getEmpresa().getNombre(), destino));
        return new ContenidoEtiqueta("CONTENEDOR", contenedor.getId(), codigoBarras, codigoBarras,
                producto, detalles, true, trazable);
    }

    private Ubicacion buscarUbicacion(Long empresaId, Long ubicacionId) {
        return ubicacionRepository.findById(ubicacionId)
                .filter(u -> u.getBodega().getEmpresa().getId().equals(empresaId))
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicación", ubicacionId));
    }

    private ContenidoEtiqueta contenidoUbicacion(Ubicacion ubicacion) {
        String codigoBarras = ubicacion.getCodigoBarras() != null && !ubicacion.getCodigoBarras().isBlank()
                ? ubicacion.getCodigoBarras()
                : ubicacion.getCodigo();
        List<String> detalles = new ArrayList<>();
        detalles.add("Bodega: " + ubicacion.getBodega().getCodigo());
        detalles.add("Nombre: " + ubicacion.getNombre());
        detalles.add("Tipo: " + ubicacion.getTipoUbicacion().name());
        if (ubicacion.getNodo() != null) {
            detalles.addAll(lineasDeRuta(ubicacion.getNodo()));
        }
        return new ContenidoEtiqueta("UBICACION", ubicacion.getId(), codigoBarras, ubicacion.getCodigo(),
                ubicacion.getNombre(), detalles);
    }

    private NodoEstructura buscarNodo(Long empresaId, Long nodoId) {
        return nodoRepository.findByIdAndEmpresaId(nodoId, empresaId)
                .filter(n -> Boolean.TRUE.equals(n.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Nodo de estructura", nodoId));
    }

    private ContenidoEtiqueta contenidoNodo(NodoEstructura nodo) {
        List<String> detalles = new ArrayList<>();
        detalles.add("Bodega: " + nodo.getBodega().getNombre());
        detalles.addAll(lineasDeRuta(nodo));
        return new ContenidoEtiqueta(nodo.getTipo().name(), nodo.getId(), nodo.getCodigoBarras(), nodo.getCodigo(),
                subtituloNodo(nodo), detalles);
    }

    private static String subtituloNodo(NodoEstructura nodo) {
        String tipo = nodo.getTipo().getEtiqueta();
        String nombre = nodo.getNombre();
        return nombre.regionMatches(true, 0, tipo, 0, tipo.length()) ? nombre : tipo + " " + nombre;
    }

    private List<String> lineasDeRuta(NodoEstructura nodo) {
        return RutaEstructura.cadena(nodo).stream()
                .map(n -> n.getTipo().getEtiqueta() + ": " + n.getSegmento()
                        + (n.getNombre().equals(n.getSegmento()) ? "" : " - " + n.getNombre()))
                .toList();
    }

    private String formatearDecimal(BigDecimal valor) {
        if (valor == null) {
            return "0";
        }
        return valor.stripTrailingZeros().toPlainString();
    }
}
