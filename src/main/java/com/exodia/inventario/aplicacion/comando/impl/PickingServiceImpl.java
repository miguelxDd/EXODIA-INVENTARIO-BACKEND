package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.repository.FiltrosDocumento;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto;
import com.exodia.inventario.aplicacion.consulta.Rotulos;

import com.exodia.inventario.aplicacion.comando.salida.ReservasDeReferencia;
import com.exodia.inventario.aplicacion.comando.salida.FiltroVendible;
import com.exodia.inventario.aplicacion.comando.salida.SurtidorPicking;
import com.exodia.inventario.aplicacion.comando.salida.ValidadorVentaPicking;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.comando.PickingService;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.infraestructura.integracion.ProduccionAdapter;
import com.exodia.inventario.infraestructura.integracion.VentasAdapter;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.evento.PickingCompletadoEvent;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.domain.modelo.picking.OrdenPicking;
import com.exodia.inventario.domain.modelo.picking.PickingLinea;
import com.exodia.inventario.domain.servicio.PoliticaFEFO;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.CrearOrdenPickingRequest;
import com.exodia.inventario.interfaz.dto.request.PickingLineaRequest;
import com.exodia.inventario.interfaz.dto.response.OrdenPickingResponse;
import com.exodia.inventario.interfaz.mapper.PickingMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.aplicacion.comando.unidad.LocalizadorUnidad;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.picking.OrdenPickingRepository;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class PickingServiceImpl implements PickingService {

    private static final FiltrosDocumento.Campos CAMPOS = new FiltrosDocumento.Campos(
            "numeroOrden", "creadoEn", r -> r.get("estado"), List.of("bodega"));

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final BloqueoProducto bloqueoProducto;
    private final ProductoAdapter productoAdapter;
    private final OrdenPickingRepository ordenPickingRepository;
    private final EmpresaRepository empresaRepository;
    private final BodegaRepository bodegaRepository;
    private final LocalizadorUnidad unidades;
    private final ContenedorRepository contenedorRepository;
    private final StockQueryService stockQueryService;
    private final BarcodeService barcodeService;
    private final ConfiguracionEmpresaService configuracionEmpresaService;
    private final PoliticaFEFO politicaFEFO;
    private final SurtidorPicking surtidor;
    private final Rotulos rotulos;
    private final ValidadorVentaPicking validadorVenta;
    private final VentasAdapter ventasAdapter;
    private final com.exodia.inventario.aplicacion.comando.salida.ViaPickingVenta viaVenta;
    private final ProduccionAdapter produccionAdapter;
    private final PickingMapper pickingMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final FiltroVendible filtroVendible;
    private final com.exodia.inventario.aplicacion.comando.salida.OrdenPorZona ordenPorZona;
    private final ReservasDeReferencia reservas;
    private final com.exodia.inventario.aplicacion.comando.costeo.CosteoService costeo;

    @Override
    @Transactional
    public OrdenPickingResponse crear(Long empresaId, CrearOrdenPickingRequest request) {
        bloqueoProducto.exigirLibre(empresaId,
                request.lineas().stream().map(l -> l.productoId()).toList());
        productoAdapter.verificar(empresaId, request.lineas().stream()
                .map(l -> request.tipoReferencia() == TipoReferencia.VENTA
                        ? ProductoAdapter.Referencia.deSalida(l.productoId(), l.unidadId())
                        : new ProductoAdapter.Referencia(l.productoId(), l.unidadId()))
                .toList(), java.util.Set.of());
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Bodega bodega = bodegaRepository.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));

        if (request.tipoPicking() == com.exodia.inventario.domain.enums.TipoPicking.ORDEN_VENTA
                && request.tipoReferencia() != TipoReferencia.VENTA) {
            throw new OperacionInvalidaException("El picking de venta requiere referencia VENTA");
        }
        if (request.tipoReferencia() == TipoReferencia.VENTA
                && (request.referenciaId() == null || request.referenciaId() <= 0)) {
            throw new OperacionInvalidaException("Se requiere el ID de venta");
        }
        if (request.tipoReferencia() == TipoReferencia.VENTA) {
            viaVenta.exigirHabilitada();
        }
        validarReferenciaExternaPicking(empresaId, request);

        String numeroOrden = barcodeService.generarBarcode(empresaId, "PKG");

        OrdenPicking orden = OrdenPicking.builder()
                .empresa(empresa)
                .numeroOrden(numeroOrden)
                .bodega(bodega)
                .tipoPicking(request.tipoPicking())
                .tipoReferencia(request.tipoReferencia())
                .referenciaId(request.referenciaId())
                .comentarios(request.comentarios())
                .build();

        for (PickingLineaRequest lineaReq : request.lineas()) {
            Unidad unidad = unidades.buscar(empresaId, lineaReq.unidadId())
                    .filter(u -> u.getEmpresa().getId().equals(empresaId))
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", lineaReq.unidadId()));

            PickingLinea linea = PickingLinea.builder()
                    .ordenPicking(orden)
                    .productoId(lineaReq.productoId())
                    .unidad(unidad)
                    .cantidadSolicitada(lineaReq.cantidadSolicitada())
                    .contenedorId(lineaReq.contenedorId())
                    .build();

            orden.getLineas().add(linea);
        }

        orden = ordenPickingRepository.save(orden);

        log.info("Orden de picking {} creada con {} lineas en bodega {} para empresa {}",
                numeroOrden, request.lineas().size(), bodega.getCodigo(), empresaId);

        return pickingMapper.toResponse(orden);
    }

    @Override
    @Transactional
    public OrdenPickingResponse ejecutar(Long empresaId, Long ordenId) {
        OrdenPicking orden = ordenPickingRepository.findByIdForUpdate(empresaId, ordenId)
                .orElseThrow(() -> new EntidadNoEncontradaException("OrdenPicking", ordenId));

        if (!"PENDIENTE".equals(orden.getEstado())) {
            throw new OperacionInvalidaException(
                    "Solo se puede ejecutar una orden en estado PENDIENTE, actual: " + orden.getEstado());
        }

        if (orden.getTipoReferencia() == TipoReferencia.VENTA) {
            validadorVenta.exigir(orden);
        }
        orden.setEstado("EN_PROCESO");

        int lineasProcesadas = 0;

        var libro = reservas.abrir(empresaId, orden.getTipoReferencia(), orden.getReferenciaId());

        bloquearCandidatos(orden, libro);
        costeo.bloquear(empresaId, orden.getLineas().stream().map(PickingLinea::getProductoId).toList());

        for (PickingLinea linea : orden.getLineas()) {
            procesarLineaPicking(orden, linea, libro);
            lineasProcesadas++;
        }

        if (orden.getTipoReferencia() == TipoReferencia.VENTA) {
            libro.cerrar();
        }
        orden.setEstado("COMPLETADO");
        orden = ordenPickingRepository.save(orden);

        log.info("Orden de picking {} ejecutada: {} lineas procesadas", orden.getNumeroOrden(), lineasProcesadas);

        eventPublisher.publishEvent(new PickingCompletadoEvent(
                orden.getId(), empresaId, orden.getBodega().getId(),
                orden.getLineas().stream()
                        .map(PickingLinea::getProductoId)
                        .distinct()
                        .toList(),
                lineasProcesadas));

        return pickingMapper.toResponse(orden);
    }

    @Override
    @Transactional(readOnly = true)
    public OrdenPickingResponse obtenerPorId(Long empresaId, Long ordenId) {
        OrdenPicking orden = ordenPickingRepository.findById(ordenId)
                .filter(o -> o.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("OrdenPicking", ordenId));
        return pickingMapper.toResponse(orden);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrdenPickingResponse> listarPorEmpresa(Long empresaId, FiltroDocumentoRequest filtro, Pageable pageable) {
        return ordenPickingRepository.findAll(FiltrosDocumento.de(empresaId, filtro, CAMPOS, alcanceBodegas.visibles(empresaId)), FiltrosDocumento.recientes(pageable))
                .map(pickingMapper::toResponse);
    }

    @Override
    @Transactional
    public OrdenPickingResponse cancelar(Long empresaId, Long ordenId) {
        OrdenPicking orden = ordenPickingRepository.findByIdForUpdate(empresaId, ordenId)
                .orElseThrow(() -> new EntidadNoEncontradaException("OrdenPicking", ordenId));

        if (!"PENDIENTE".equals(orden.getEstado())) {
            throw new OperacionInvalidaException(
                    "Solo se puede cancelar una orden en estado PENDIENTE, actual: " + orden.getEstado());
        }

        orden.setEstado("CANCELADO");
        orden = ordenPickingRepository.save(orden);

        log.info("Orden de picking {} cancelada", orden.getNumeroOrden());

        return pickingMapper.toResponse(orden);
    }

    /** Se bloquea todo de una vez y por id, antes de leer saldos, para que dos salidas no se crucen. */
    private void bloquearCandidatos(OrdenPicking orden, ReservasDeReferencia.Libro libro) {
        Long empresaId = orden.getEmpresa().getId();
        Long bodegaId = orden.getBodega().getId();
        String politica = configuracionEmpresaService.obtenerEntidadOCrear(empresaId).getPoliticaSalida();
        var ids = new java.util.TreeSet<Long>();
        for (PickingLinea linea : orden.getLineas()) {
            if (linea.getContenedorId() != null) {
                ids.add(linea.getContenedorId());
                continue;
            }
            if ("MANUAL".equals(politica)) {
                continue;
            }
            disponibles(politica, empresaId, linea, bodegaId)
                    .forEach(d -> ids.add(d.getContenedorId()));
            ids.addAll(libro.contenedores(linea.getProductoId(), bodegaId));
        }
        ids.forEach(id -> contenedorRepository.findByIdForUpdate(empresaId, id));
    }

    private List<ContenedorStockProjection> disponibles(String politica, Long empresaId, PickingLinea linea,
                                                        Long bodegaId) {
        Long productoId = linea.getProductoId();
        Long unidadId = linea.getUnidad().getId();
        return "FIFO".equals(politica)
                ? stockQueryService.obtenerContenedoresDisponiblesFIFO(empresaId, productoId, bodegaId, unidadId)
                : stockQueryService.obtenerContenedoresDisponiblesFEFO(empresaId, productoId, bodegaId, unidadId);
    }

    private void procesarLineaPicking(OrdenPicking orden, PickingLinea linea, ReservasDeReferencia.Libro libro) {
        Long bodegaId = orden.getBodega().getId();
        Long empresaId = orden.getEmpresa().getId();

        // Consultar politica de salida configurada
        ConfiguracionEmpresa configEmpresa = configuracionEmpresaService.obtenerEntidadOCrear(empresaId);
        String politica = configEmpresa.getPoliticaSalida();

        if ("MANUAL".equals(politica) || linea.getContenedorId() != null) {
            procesarLineaManual(orden, linea, libro);
            return;
        }

        // Obtener contenedores disponibles segun politica
        List<ContenedorStockProjection> disponibles = disponibles(politica, empresaId, linea, bodegaId);

        List<PoliticaFEFO.ContenedorConStock> contenedoresConStock = new ArrayList<>(
                ordenPorZona.ordenar(empresaId, filtroVendible.filtrar(empresaId, disponibles),
                                d -> contenedorRepository.findById(d.getContenedorId()).orElseThrow(), politica).stream()
                        .map(p -> new PoliticaFEFO.ContenedorConStock(p.getContenedorId(), p.getFechaVencimiento(), null,
                                p.getCantidadDisponible().add(libro.pendienteEn(p.getContenedorId()))))
                        .toList());

        List<PoliticaFEFO.AsignacionContenedor> asignaciones;
        if (!libro.vacio()) {
            agregarReservadosPorCompleto(contenedoresConStock, libro, empresaId, linea, bodegaId);
            asignaciones = libro.asignar(contenedoresConStock, linea.getCantidadSolicitada(), politicaFEFO);
        } else {
            // El orden ya viene de la consulta (FEFO o FIFO) y de la preferencia de zona.
            asignaciones = politicaFEFO.seleccionarContenedoresEnOrden(contenedoresConStock,
                    linea.getCantidadSolicitada());
        }

        BigDecimal totalAsignado = asignaciones.stream()
                .map(PoliticaFEFO.AsignacionContenedor::cantidad)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalAsignado.compareTo(linea.getCantidadSolicitada()) < 0) {
            throw StockInsuficienteException.deProducto(rotulos.producto(empresaId, linea.getProductoId())
                    + " en " + rotulos.unidad(empresaId, linea.getUnidad().getId()),
                    linea.getCantidadSolicitada(), totalAsignado);
        }

        procesarAsignaciones(orden, linea, asignaciones, libro);
    }

    private void agregarReservadosPorCompleto(List<PoliticaFEFO.ContenedorConStock> candidatos,
                                              ReservasDeReferencia.Libro libro, Long empresaId,
                                              PickingLinea linea, Long bodegaId) {
        for (Long id : libro.contenedores(linea.getProductoId(), bodegaId)) {
            if (candidatos.stream().anyMatch(c -> c.id().equals(id))) {
                continue;
            }
            contenedorRepository.findById(id)
                    .filter(c -> c.getUnidad().getId().equals(linea.getUnidad().getId()))
                    .filter(c -> filtroVendible.impedimento(empresaId, c).isEmpty())
                    .ifPresent(c -> candidatos.add(new PoliticaFEFO.ContenedorConStock(id, c.getFechaVencimiento(), null,
                            stockQueryService.obtenerStockDisponible(id).add(libro.pendienteEn(id)))));
        }
    }

    /**
     * Procesa una linea con politica MANUAL: el contenedorId debe venir en la linea.
     */
    private void procesarLineaManual(OrdenPicking orden, PickingLinea linea, ReservasDeReferencia.Libro libro) {
        if (linea.getContenedorId() == null) {
            throw new OperacionInvalidaException("Política MANUAL requiere contenedorId en la línea del "
                    + rotulos.producto(orden.getEmpresa().getId(), linea.getProductoId()));
        }

        List<PoliticaFEFO.AsignacionContenedor> asignaciones = List.of(
                new PoliticaFEFO.AsignacionContenedor(linea.getContenedorId(), linea.getCantidadSolicitada()));

        procesarAsignaciones(orden, linea, asignaciones, libro);
    }

    /**
     * Procesa asignaciones de contenedores: locks, validacion, operaciones, estado.
     */
    private void procesarAsignaciones(OrdenPicking orden, PickingLinea linea,
                                       List<PoliticaFEFO.AsignacionContenedor> asignaciones,
                                       ReservasDeReferencia.Libro libro) {
        // Ordenar IDs para locks secuenciales
        List<Long> idsOrdenados = asignaciones.stream()
                .map(PoliticaFEFO.AsignacionContenedor::contenedorId)
                .sorted()
                .toList();

        // Adquirir locks pesimistas en orden
        List<Contenedor> contenedoresLocked = new ArrayList<>();
        for (Long id : idsOrdenados) {
            Contenedor c = contenedorRepository.findByIdForUpdate(orden.getEmpresa().getId(), id)
                    .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id));
            contenedoresLocked.add(c);
        }

        for (PoliticaFEFO.AsignacionContenedor asignacion : asignaciones) {
            Contenedor contenedor = contenedoresLocked.stream()
                    .filter(c -> c.getId().equals(asignacion.contenedorId()))
                    .findFirst()
                    .orElseThrow();
            surtidor.surtir(orden, linea, contenedor, asignacion.cantidad(), libro);
        }
    }

    private void validarReferenciaExternaPicking(Long empresaId, CrearOrdenPickingRequest request) {
        if (request.tipoReferencia() == null || request.referenciaId() == null) {
            return;
        }

        if (request.tipoReferencia() == TipoReferencia.VENTA) {
            ventasAdapter.validarPedidoDespachable(
                    empresaId,
                    request.referenciaId(),
                    request.bodegaId(),
                    request.lineas().stream()
                            .map(linea -> new VentasAdapter.LineaVentaSolicitud(
                                    linea.productoId(),
                                    linea.unidadId(),
                                    linea.cantidadSolicitada()))
                            .toList());
        }

        if (request.tipoReferencia() == TipoReferencia.ORDEN_PRODUCCION) {
            produccionAdapter.validarConsumoProduccion(
                    empresaId,
                    request.referenciaId(),
                    request.lineas().stream()
                            .map(linea -> new ProduccionAdapter.LineaProduccion(
                                    linea.productoId(),
                                    linea.unidadId(),
                                    linea.cantidadSolicitada()))
                            .toList());
        }
    }
}
