package com.exodia.inventario.aplicacion.comando.salida;

import com.exodia.inventario.aplicacion.consulta.Rotulos;

import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.domain.politica.PoliticaOrdenSalida;
import com.exodia.inventario.domain.servicio.PoliticaFEFO;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.LoteNoDisponibleException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.SalidaManualIncompletaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.AjusteVentaLineaRequest;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;


/**
 * Elige de qué contenedores sale cada línea de una venta: un contenedor pedido manda; si no, un lote pedido
 * acota la búsqueda; con política MANUAL hace falta uno de los dos. Las reservas de la propia venta cuentan
 * como disponibles para ella; las demás se respetan.
 */
@Component
@RequiredArgsConstructor
public class SelectorStockVenta {

    private static final String MANUAL = "MANUAL";

    private final StockQueryService stockQueryService;
    private final ContenedorRepository contenedorRepository;
    private final LoteRepository loteRepository;
    private final ReservasDeReferencia reservas;
    private final PoliticaFEFO politicaFEFO;
    private final FiltroVendible filtro;
    private final OrdenPorZona ordenPorZona;
    private final Rotulos rotulos;
    private final List<PoliticaOrdenSalida> ordenes;

    public Seleccion preparar(Long empresaId, Long bodegaId, Long ventaId, String politica,
                              List<AjusteVentaLineaRequest> lineas) {
        Map<AjusteVentaLineaRequest, Set<Long>> lotes = new IdentityHashMap<>();
        for (AjusteVentaLineaRequest linea : lineas) {
            if (linea.loteId() != null || linea.numeroLote() != null) {
                lotes.put(linea, resolverLotes(empresaId, linea));
            }
        }
        var libro = reservas.abrir(empresaId, TipoReferencia.VENTA, ventaId);

        var candidatos = new TreeSet<Long>();
        var porProducto = new HashMap<Clave, List<Long>>();
        for (AjusteVentaLineaRequest linea : lineas) {
            if (linea.contenedorId() != null) {
                candidatos.add(linea.contenedorId());
            } else if (MANUAL.equals(politica) && !lotes.containsKey(linea)) {
                throw new SalidaManualIncompletaException(rotulos.producto(empresaId, linea.productoId()));
            } else {
                var ids = porProducto.computeIfAbsent(Clave.de(linea), clave -> disponibles(
                        empresaId, clave, bodegaId, politica).stream()
                        .map(ContenedorStockProjection::getContenedorId).collect(Collectors.toList()));
                libro.contenedores(linea.productoId(), bodegaId).stream()
                        .filter(id -> !ids.contains(id))
                        .forEach(ids::add);
                candidatos.addAll(ids);
            }
        }

        // Todos los bloqueos se toman de una vez y por id para que dos ventas no se crucen.
        var bloqueados = new LinkedHashMap<Long, Contenedor>();
        for (Long id : candidatos) {
            bloqueados.put(id, contenedorRepository.findByIdForUpdate(id)
                    .filter(c -> c.getEmpresa().getId().equals(empresaId))
                    .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id)));
        }
        return new Seleccion(empresaId, politica, lineas, lotes, porProducto, bloqueados, libro);
    }

    private record Clave(Long productoId, Long unidadId) {
        static Clave de(AjusteVentaLineaRequest linea) {
            return new Clave(linea.productoId(), linea.unidadId());
        }
    }

    private List<ContenedorStockProjection> disponibles(Long empresaId, Clave clave, Long bodegaId,
                                                        String politica) {
        return "FIFO".equals(politica)
                ? stockQueryService.obtenerContenedoresDisponiblesFIFO(
                        empresaId, clave.productoId(), bodegaId, clave.unidadId())
                : stockQueryService.obtenerContenedoresDisponiblesFEFO(
                        empresaId, clave.productoId(), bodegaId, clave.unidadId());
    }

    private String resolverNumero(Long empresaId, Long loteId) {
        return loteRepository.findByIdAndEmpresaId(loteId, empresaId).map(Lote::getNumeroLote).orElse("pedido");
    }

    /** Los lotes que la línea acota, en forma comparable; nulo si no pide ninguno. */
    public String lotesPedidos(Long empresaId, AjusteVentaLineaRequest linea) {
        if (linea.loteId() == null && linea.numeroLote() == null) {
            return null;
        }
        return resolverLotes(empresaId, linea).stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
    }

    private Set<Long> resolverLotes(Long empresaId, AjusteVentaLineaRequest linea) {
        List<Lote> encontrados;
        if (linea.loteId() != null) {
            Lote lote = loteRepository.findByIdAndEmpresaId(linea.loteId(), empresaId)
                    .orElseThrow(() -> new EntidadNoEncontradaException("Lote", linea.loteId()));
            if (!lote.getProductoId().equals(linea.productoId())
                    || linea.numeroLote() != null && !linea.numeroLote().equals(lote.getNumeroLote())) {
                throw new OperacionInvalidaException("El lote " + lote.getNumeroLote() + " no corresponde al "
                        + rotulos.producto(empresaId, linea.productoId()) + " o al número de lote pedido");
            }
            encontrados = List.of(lote);
        } else {
            encontrados = loteRepository.findAllByEmpresaIdAndNumeroLoteAndProductoId(
                    empresaId, linea.numeroLote(), linea.productoId());
            if (encontrados.isEmpty()) {
                throw new EntidadNoEncontradaException("Lote", linea.numeroLote());
            }
        }
        return encontrados.stream().map(Lote::getId).collect(Collectors.toSet());
    }

    public class Seleccion {

        private final Long empresaId;
        private final String politica;
        private final List<AjusteVentaLineaRequest> lineas;
        private final Map<AjusteVentaLineaRequest, Set<Long>> lotes;
        private final Map<Clave, List<Long>> porProducto;
        private final Map<Long, Contenedor> bloqueados;
        private final ReservasDeReferencia.Libro libro;

        private Seleccion(Long empresaId, String politica, List<AjusteVentaLineaRequest> lineas,
                          Map<AjusteVentaLineaRequest, Set<Long>> lotes, Map<Clave, List<Long>> porProducto,
                          Map<Long, Contenedor> bloqueados, ReservasDeReferencia.Libro libro) {
            this.empresaId = empresaId;
            this.politica = politica;
            this.lineas = lineas;
            this.lotes = lotes;
            this.porProducto = porProducto;
            this.bloqueados = bloqueados;
            this.libro = libro;
        }

        /** Primero las que piden contenedor y luego las de lote, para que las demás no se los lleven. */
        public List<AjusteVentaLineaRequest> lineasEnOrdenDeAsignacion() {
            return lineas.stream()
                    .sorted(Comparator.comparing((AjusteVentaLineaRequest l) -> l.contenedorId() == null)
                            .thenComparing(l -> !lotes.containsKey(l)))
                    .toList();
        }

        public Contenedor contenedor(Long id) {
            return bloqueados.get(id);
        }

        public BigDecimal disponible(Long contenedorId) {
            return stockQueryService.obtenerStockDisponible(contenedorId).add(libro.pendienteEn(contenedorId));
        }

        public List<PoliticaFEFO.AsignacionContenedor> asignar(AjusteVentaLineaRequest linea) {
            return asignar(linea, contenedor -> java.util.Optional.empty());
        }

        public List<PoliticaFEFO.AsignacionContenedor> asignar(AjusteVentaLineaRequest linea,
                java.util.function.Function<Contenedor, java.util.Optional<String>> restriccion) {
            Set<Long> pedidos = lotes.get(linea);
            if (linea.contenedorId() != null) {
                Contenedor contenedor = bloqueados.get(linea.contenedorId());
                if (pedidos != null && (contenedor.getLote() == null
                        || !pedidos.contains(contenedor.getLote().getId()))) {
                    throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras()
                            + " no pertenece al lote pedido");
                }
                filtro.impedimento(empresaId, contenedor).or(() -> restriccion.apply(contenedor)).ifPresent(motivo -> {
                    throw new LoteNoDisponibleException("El contenedor " + contenedor.getCodigoBarras()
                            + " no se puede vender: " + motivo);
                });
                return List.of(new PoliticaFEFO.AsignacionContenedor(linea.contenedorId(), linea.cantidad()));
            }

            List<Contenedor> candidatos = porProducto.get(Clave.de(linea)).stream()
                    .map(bloqueados::get)
                    .filter(c -> c.getUnidad().getId().equals(linea.unidadId()))
                    .filter(c -> pedidos == null || c.getLote() != null && pedidos.contains(c.getLote().getId()))
                    .filter(c -> Boolean.TRUE.equals(c.getEstado().getPermitePicking()))
                    .sorted(orden().orden())
                    .toList();
            candidatos = ordenPorZona.ordenar(empresaId, candidatos, c -> c, orden().codigo());
            var motivos = new ArrayList<String>();
            var conStock = new ArrayList<PoliticaFEFO.ContenedorConStock>();
            for (Contenedor c : candidatos) {
                var impedimento = filtro.impedimento(empresaId, c).or(() -> restriccion.apply(c));
                if (impedimento.isPresent()) {
                    motivos.add(impedimento.get());
                } else {
                    conStock.add(new PoliticaFEFO.ContenedorConStock(
                            c.getId(), c.getFechaVencimiento(), c.getCreadoEn(), disponible(c.getId())));
                }
            }
            var asignaciones = libro.asignar(conStock, linea.cantidad(), politicaFEFO);
            BigDecimal total = asignaciones.stream()
                    .map(PoliticaFEFO.AsignacionContenedor::cantidad)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (total.compareTo(linea.cantidad()) < 0) {
                if (pedidos == null) {
                    throw StockInsuficienteException.deProducto(rotulos.producto(empresaId, linea.productoId())
                            + " en " + rotulos.unidad(empresaId, linea.unidadId()), linea.cantidad(), total);
                }
                throw new LoteNoDisponibleException(String.format(
                        "El lote %s del %s no alcanza en la bodega: solicitado %s, disponible %s%s",
                        linea.numeroLote() != null ? linea.numeroLote()
                                : resolverNumero(empresaId, linea.loteId()),
                        rotulos.producto(empresaId, linea.productoId()), linea.cantidad().toPlainString(),
                        total.toPlainString(),
                        motivos.isEmpty() ? "" : " (" + motivos.getFirst() + ")"));
            }
            return asignaciones;
        }

        private PoliticaOrdenSalida orden() {
            String codigo = MANUAL.equals(politica) ? "FEFO" : politica;
            return ordenes.stream().filter(o -> o.codigo().equals(codigo)).findFirst()
                    .orElseThrow(() -> new OperacionInvalidaException("Política de salida no admitida: " + codigo));
        }

        public void consumir(Long contenedorId, BigDecimal cantidad) {
            libro.consumir(contenedorId, cantidad);
        }

        public void cerrarReservasDeLaVenta() {
            libro.cerrar();
        }
    }
}
