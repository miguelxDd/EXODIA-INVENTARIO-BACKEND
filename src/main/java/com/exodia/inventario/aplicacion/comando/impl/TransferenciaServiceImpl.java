package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.repository.FiltrosDocumento;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import com.exodia.inventario.aplicacion.comando.ingreso.GuardiaIngreso;
import com.exodia.inventario.aplicacion.comando.ingreso.Ingreso;
import com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto;
import com.exodia.inventario.aplicacion.comando.salida.FiltroVendible;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.TransferenciaService;
import com.exodia.inventario.aplicacion.comando.traslado.ReservaTraslado;
import com.exodia.inventario.aplicacion.comando.traslado.ValidadorTraslado;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.EstadoContenedorCodigo;
import com.exodia.inventario.domain.enums.EstadoTransferenciaCodigo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.enums.TipoTransferencia;
import com.exodia.inventario.domain.evento.TransferenciaDespachadaEvent;
import com.exodia.inventario.domain.evento.TransferenciaRecibidaEvent;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.EstadoContenedor;
import com.exodia.inventario.domain.modelo.catalogo.EstadoTransferencia;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.domain.modelo.transferencia.Transferencia;
import com.exodia.inventario.domain.modelo.transferencia.TransferenciaContenedor;
import com.exodia.inventario.domain.modelo.transferencia.TransferenciaContenedorEntrada;
import com.exodia.inventario.domain.modelo.transferencia.TransferenciaLinea;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.domain.servicio.PoliticaFEFO;
import com.exodia.inventario.domain.servicio.ValidadorEstadoTransferencia;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.EstadoTransferenciaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.CrearTransferenciaRequest;
import com.exodia.inventario.interfaz.dto.request.RecibirTransferenciaRequest;
import com.exodia.inventario.interfaz.dto.request.TransferenciaLineaRequest;
import com.exodia.inventario.interfaz.dto.response.TransferenciaResponse;
import com.exodia.inventario.interfaz.mapper.TransferenciaMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.EstadoContenedorRepository;
import com.exodia.inventario.repository.catalogo.EstadoTransferenciaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.aplicacion.comando.unidad.LocalizadorUnidad;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import com.exodia.inventario.repository.transferencia.TransferenciaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransferenciaServiceImpl implements TransferenciaService {

    private static final FiltrosDocumento.Campos CAMPOS = new FiltrosDocumento.Campos(
            "numeroTransferencia", "creadoEn", r -> r.get("estadoTransferencia").get("codigo"), List.of("bodegaOrigen", "bodegaDestino"));

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final BloqueoProducto bloqueoProducto;
    private final ProductoAdapter productoAdapter;
    private final TransferenciaRepository transferenciaRepository;
    private final EmpresaRepository empresaRepository;
    private final BodegaRepository bodegaRepository;
    private final UbicacionRepository ubicacionRepository;
    private final LocalizadorUnidad unidades;
    private final ContenedorRepository contenedorRepository;
    private final EstadoTransferenciaRepository estadoTransferenciaRepository;
    private final EstadoContenedorRepository estadoContenedorRepository;
    private final OperacionService operacionService;
    private final StockQueryService stockQueryService;
    private final BarcodeService barcodeService;
    private final com.exodia.inventario.aplicacion.comando.AsignadorSscc asignadorSscc;
    private final ConfiguracionEmpresaService configuracionEmpresaService;
    private final ValidadorEstadoTransferencia validadorEstado;
    private final PoliticaFEFO politicaFEFO;
    private final FiltroVendible filtroVendible;
    private final GuardiaIngreso guardia;
    private final PoliticaDeduccionStock politicaDeduccionStock;
    private final TransferenciaMapper transferenciaMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final ValidadorTraslado validadorTraslado;
    private final ReservaTraslado reservaTraslado;

    // ── Crear (BORRADOR) ─────────────────────────────────────────────────────

    @Override
    @Transactional
    public TransferenciaResponse crear(Long empresaId, CrearTransferenciaRequest request) {
        bloqueoProducto.exigirLibre(empresaId,
                request.lineas().stream().map(l -> l.productoId()).toList());
        productoAdapter.verificar(empresaId, referencias(request.lineas()), java.util.Set.of());
        Empresa empresa = buscarEmpresa(empresaId);

        Bodega bodegaOrigen = buscarBodega(empresaId, request.bodegaOrigenId());
        Bodega bodegaDestino = buscarBodega(empresaId, request.bodegaDestinoId());

        if (bodegaOrigen.getId().equals(bodegaDestino.getId())) {
            throw new OperacionInvalidaException("La bodega origen y destino no pueden ser la misma");
        }

        EstadoTransferencia estadoBorrador = buscarEstadoTransferencia(
                EstadoTransferenciaCodigo.BORRADOR);

        String numero = barcodeService.generarBarcode(empresaId, "TRF");

        Transferencia transferencia = Transferencia.builder()
                .empresa(empresa)
                .numeroTransferencia(numero)
                .tipoTransferencia(TipoTransferencia.valueOf(request.tipoTransferencia()))
                .bodegaOrigen(bodegaOrigen)
                .bodegaDestino(bodegaDestino)
                .estadoTransferencia(estadoBorrador)
                .comentarios(request.comentarios())
                .build();

        agregarLineas(empresaId, transferencia, request.lineas());
        validadorTraslado.exigirContenedores(transferencia);

        transferencia = transferenciaRepository.save(transferencia);
        log.info("Transferencia {} creada: {} -> {} ({} lineas)",
                numero, bodegaOrigen.getCodigo(), bodegaDestino.getCodigo(),
                request.lineas().size());

        return transferenciaMapper.toResponse(transferencia);
    }

    // ── Confirmar (BORRADOR -> CONFIRMADO) ───────────────────────────────────

    @Override
    @Transactional
    public TransferenciaResponse confirmar(Long empresaId, Long transferenciaId, Boolean reservar) {
        Transferencia transferencia = buscarParaModificar(empresaId, transferenciaId);

        validarYTransicionar(transferencia, EstadoTransferenciaCodigo.CONFIRMADO);

        if (transferencia.getLineas().isEmpty()) {
            throw new OperacionInvalidaException(
                    "No se puede confirmar una transferencia sin líneas");
        }
        validadorTraslado.exigirContenedores(transferencia);
        reservaTraslado.reservarSiProcede(transferencia, reservar);

        transferencia = transferenciaRepository.save(transferencia);
        log.info("Transferencia {} confirmada", transferencia.getNumeroTransferencia());

        return transferenciaMapper.toResponse(transferencia);
    }

    // ── Despachar (CONFIRMADO -> DESPACHADO -> EN_TRANSITO) ──────────────────

    @Override
    @Transactional
    public TransferenciaResponse despachar(Long empresaId, Long transferenciaId) {
        Transferencia transferencia = buscarParaModificar(empresaId, transferenciaId);

        validarYTransicionar(transferencia, EstadoTransferenciaCodigo.DESPACHADO);

        EstadoContenedor estadoEnTransito = estadoContenedorRepository
                .findByCodigo(EstadoContenedorCodigo.EN_TRANSITO.getCodigo())
                .orElseThrow(() -> new OperacionInvalidaException(
                        "Estado EN_TRANSITO no encontrado en catálogo"));

        reservaTraslado.consumir(transferencia);

        List<Long> contenedorIdsAfectados = new ArrayList<>();

        if (transferencia.getTipoTransferencia() == TipoTransferencia.POR_PRODUCTO) {
            bloquearCandidatos(transferencia, empresaId);
            for (TransferenciaLinea linea : transferencia.getLineas()) {
                List<TransferenciaContenedor> asignados = resolverContenedoresFEFO(
                        transferencia, linea, empresaId, estadoEnTransito);

                BigDecimal totalDespachado = BigDecimal.ZERO;
                for (TransferenciaContenedor tc : asignados) {
                    transferencia.getContenedores().add(tc);
                    contenedorIdsAfectados.add(tc.getContenedor().getId());
                    totalDespachado = totalDespachado.add(tc.getCantidad());
                }
                linea.setCantidadDespachada(totalDespachado);
            }
        } else {
            // POR_CONTENEDOR: los contenedores se indican explicitamente en cada linea
            despacharContenedoresExplicitos(transferencia, empresaId, estadoEnTransito,
                    contenedorIdsAfectados);
        }

        // Transicionar a EN_TRANSITO
        EstadoTransferencia estadoTransito = buscarEstadoTransferencia(
                EstadoTransferenciaCodigo.EN_TRANSITO);
        transferencia.setEstadoTransferencia(estadoTransito);
        transferencia.setFechaDespacho(OffsetDateTime.now());

        transferencia = transferenciaRepository.save(transferencia);
        log.info("Transferencia {} despachada con {} contenedores",
                transferencia.getNumeroTransferencia(), contenedorIdsAfectados.size());

        eventPublisher.publishEvent(new TransferenciaDespachadaEvent(
                transferencia.getId(), empresaId,
                transferencia.getBodegaOrigen().getId(),
                transferencia.getBodegaDestino().getId(),
                contenedorIdsAfectados));

        return transferenciaMapper.toResponse(transferencia);
    }

    private void bloquearCandidatos(Transferencia transferencia, Long empresaId) {
        String politica = configuracionEmpresaService.obtenerEntidadOCrear(empresaId).getPoliticaSalida();
        Long bodegaId = transferencia.getBodegaOrigen().getId();
        var ids = new java.util.TreeSet<Long>();
        for (TransferenciaLinea linea : transferencia.getLineas()) {
            ("FIFO".equals(politica)
                    ? stockQueryService.obtenerContenedoresDisponiblesFIFO(empresaId, linea.getProductoId(), bodegaId,
                            linea.getUnidad().getId())
                    : stockQueryService.obtenerContenedoresDisponiblesFEFO(empresaId, linea.getProductoId(), bodegaId,
                            linea.getUnidad().getId()))
                    .forEach(d -> ids.add(d.getContenedorId()));
        }
        ids.forEach(id -> contenedorRepository.findByIdForUpdate(empresaId, id));
    }

    // ── Recibir (EN_TRANSITO -> RECIBIDO_PARCIAL / RECIBIDO_COMPLETO) ────────

    @Override
    @Transactional
    public TransferenciaResponse recibir(Long empresaId, Long transferenciaId,
                                          RecibirTransferenciaRequest request) {
        Transferencia transferencia = buscarParaModificar(empresaId, transferenciaId);

        EstadoTransferenciaCodigo estadoActual = EstadoTransferenciaCodigo.valueOf(
                transferencia.getEstadoTransferencia().getCodigo());

        // Validar que esta en estado que permite recepcion
        if (estadoActual != EstadoTransferenciaCodigo.EN_TRANSITO
                && estadoActual != EstadoTransferenciaCodigo.RECIBIDO_PARCIAL) {
            throw new EstadoTransferenciaException(
                    estadoActual.getCodigo(), "RECIBIDO");
        }

        Long bodegaDestinoId = transferencia.getBodegaDestino().getId();

        Ubicacion ubicacionDestino = ubicacionRepository.findById(request.ubicacionDestinoId())
                .filter(u -> u.getBodega().getId().equals(bodegaDestinoId))
                .orElseThrow(() -> new EntidadNoEncontradaException(
                        "Ubicación", request.ubicacionDestinoId()));

        EstadoContenedor estadoDisponible = estadoContenedorRepository
                .findByCodigo(EstadoContenedorCodigo.DISPONIBLE.getCodigo())
                .orElseThrow(() -> new OperacionInvalidaException(
                        "Estado DISPONIBLE no encontrado en catálogo"));

        List<Long> contenedorIdsRecibidos = new ArrayList<>();

        for (RecibirTransferenciaRequest.RecepcionContenedorRequest recepcion : request.contenedores()) {
            TransferenciaContenedor tc = transferencia.getContenedores().stream()
                    .filter(c -> c.getContenedor().getId().equals(recepcion.contenedorId()))
                    .filter(c -> !Boolean.TRUE.equals(c.getRecibido()))
                    .findFirst()
                    .orElseThrow(() -> new OperacionInvalidaException(
                            "El contenedor indicado no está en la transferencia o ya se recibió"));

            Contenedor contenedorOrigen = tc.getContenedor();
            BigDecimal pendientePorRecibir = tc.getCantidad().subtract(tc.getCantidadRecibida());
            BigDecimal cantidadRecibida = recepcion.cantidadRecibida() != null
                    ? recepcion.cantidadRecibida() : pendientePorRecibir;

            // Validar que cantidadRecibida no exceda lo pendiente por recibir
            if (cantidadRecibida.compareTo(pendientePorRecibir) > 0) {
                throw new OperacionInvalidaException("La cantidad recibida (" + cantidadRecibida.toPlainString() + ") excede lo pendiente ("
                        + pendientePorRecibir.toPlainString() + ") del contenedor " + contenedorOrigen.getCodigoBarras());
            }
            if (cantidadRecibida.compareTo(BigDecimal.ZERO) <= 0) {
                throw new OperacionInvalidaException("La cantidad recibida del contenedor " + contenedorOrigen.getCodigoBarras() + " debe ser mayor a cero");
            }

            // Determinar si el contenedor fue totalmente tomado (stock remanente = 0 en origen)
            BigDecimal stockRemanente = stockQueryService.obtenerStockContenedor(contenedorOrigen.getId());
            boolean contenedorVacio = stockRemanente.compareTo(BigDecimal.ZERO) <= 0;

            Ubicacion ubicacionOrigen = contenedorOrigen.getUbicacion();
            String motivo = request.comentarios() != null ? request.comentarios() : transferencia.getComentarios();
            Contenedor contenedorDestino;
            if (contenedorVacio) {
                guardia.exigir(new Ingreso(contenedorOrigen, ubicacionOrigen, ubicacionDestino, motivo));
                // Contenedor completamente tomado: moverlo a destino
                contenedorOrigen.setBodega(transferencia.getBodegaDestino());
                contenedorOrigen.setUbicacion(ubicacionDestino);
                contenedorOrigen.setEstado(estadoDisponible);
                contenedorRepository.save(contenedorOrigen);
                contenedorDestino = contenedorOrigen;
            } else {
                // Contenedor parcialmente tomado: crear nuevo contenedor en destino
                String nuevoBarcode = barcodeService.generarBarcode(empresaId);
                contenedorDestino = Contenedor.builder()
                        .empresa(contenedorOrigen.getEmpresa())
                        .codigoBarras(nuevoBarcode)
                        .productoId(contenedorOrigen.getProductoId())
                        .proveedorId(contenedorOrigen.getProveedorId())
                        .unidad(contenedorOrigen.getUnidad())
                        .bodega(transferencia.getBodegaDestino())
                        .ubicacion(ubicacionDestino)
                        .precioUnitario(contenedorOrigen.getPrecioUnitario())
                        .lote(contenedorOrigen.getLote())
                        .numeroLote(contenedorOrigen.getNumeroLote())
                        .fechaVencimiento(contenedorOrigen.getFechaVencimiento())
                        .estado(estadoDisponible)
                        .build();
                guardia.exigir(new Ingreso(contenedorDestino, ubicacionOrigen, ubicacionDestino, motivo));
                asignadorSscc.asignar(contenedorDestino);
                contenedorDestino = contenedorRepository.save(contenedorDestino);
            }

            // Crear operacion ENTRADA_TRANSFERENCIA en el contenedor destino
            Operacion opEntrada = operacionService.crearOperacion(
                    contenedorDestino,
                    TipoOperacionCodigo.ENTRADA_TRANSFERENCIA,
                    cantidadRecibida,
                    "Recepción transferencia " + transferencia.getNumeroTransferencia(),
                    TipoReferencia.TRANSFERENCIA,
                    transferencia.getId(),
                    tc.getId());

            // Registrar entrada en historial de recepciones parciales
            TransferenciaContenedorEntrada entrada = TransferenciaContenedorEntrada.builder()
                    .transferenciaContenedor(tc)
                    .operacionEntrada(opEntrada)
                    .cantidadRecibida(cantidadRecibida)
                    .contenedorDestino(contenedorDestino)
                    .build();
            tc.getEntradas().add(entrada);

            // Acumular cantidad recibida; marcar recibido solo si se cubrió todo
            tc.setCantidadRecibida(tc.getCantidadRecibida().add(cantidadRecibida));
            if (tc.getCantidadRecibida().compareTo(tc.getCantidad()) >= 0) {
                tc.setRecibido(true);
            }
            tc.setOperacionEntrada(opEntrada);
            contenedorIdsRecibidos.add(contenedorDestino.getId());

            // Actualizar cantidad recibida en la linea correspondiente
            actualizarCantidadRecibidaEnLinea(transferencia, tc.getTransferenciaLineaId(),
                    contenedorOrigen.getProductoId(), cantidadRecibida);
        }

        // Determinar si recepcion es completa o parcial
        boolean todosRecibidos = transferencia.getContenedores().stream()
                .allMatch(c -> Boolean.TRUE.equals(c.getRecibido()));

        EstadoTransferenciaCodigo nuevoEstado = todosRecibidos
                ? EstadoTransferenciaCodigo.RECIBIDO_COMPLETO
                : EstadoTransferenciaCodigo.RECIBIDO_PARCIAL;

        EstadoTransferencia estadoNuevo = buscarEstadoTransferencia(nuevoEstado);
        transferencia.setEstadoTransferencia(estadoNuevo);

        if (todosRecibidos) {
            transferencia.setFechaRecepcion(OffsetDateTime.now());
        }

        transferencia = transferenciaRepository.save(transferencia);
        log.info("Transferencia {} recibida ({}): {} contenedores",
                transferencia.getNumeroTransferencia(), nuevoEstado.getCodigo(),
                contenedorIdsRecibidos.size());

        eventPublisher.publishEvent(new TransferenciaRecibidaEvent(
                transferencia.getId(), empresaId,
                transferencia.getBodegaDestino().getId(),
                contenedorIdsRecibidos, todosRecibidos));

        return transferenciaMapper.toResponse(transferencia);
    }

    // ── Cancelar (BORRADOR/CONFIRMADO -> CANCELADO) ──────────────────────────

    @Override
    @Transactional
    public TransferenciaResponse cancelar(Long empresaId, Long transferenciaId) {
        Transferencia transferencia = buscarParaModificar(empresaId, transferenciaId);

        validarYTransicionar(transferencia, EstadoTransferenciaCodigo.CANCELADO);
        reservaTraslado.liberar(transferencia);

        transferencia = transferenciaRepository.save(transferencia);
        log.info("Transferencia {} cancelada", transferencia.getNumeroTransferencia());

        return transferenciaMapper.toResponse(transferencia);
    }

    @Override
    @Transactional
    public TransferenciaResponse reemplazarLineas(Long empresaId, Long transferenciaId,
                                                  List<TransferenciaLineaRequest> lineas) {
        bloqueoProducto.exigirLibre(empresaId, lineas.stream().map(l -> l.productoId()).toList());
        Transferencia transferencia = buscarParaModificar(empresaId, transferenciaId);
        String estado = transferencia.getEstadoTransferencia().getCodigo();
        if (!EstadoTransferenciaCodigo.BORRADOR.getCodigo().equals(estado)) {
            throw new EstadoTransferenciaException(estado, "EDITADA");
        }
        productoAdapter.verificar(empresaId, referencias(lineas), java.util.Set.of());

        transferencia.getLineas().clear();
        agregarLineas(empresaId, transferencia, lineas);
        validadorTraslado.exigirContenedores(transferencia);
        validadorTraslado.exigirLineasCoherentes(transferencia);

        transferencia = transferenciaRepository.saveAndFlush(transferencia);
        log.info("Transferencia {} editada ({} lineas)", transferencia.getNumeroTransferencia(), lineas.size());
        return transferenciaMapper.toResponse(transferencia);
    }

    // ── Consultas ────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public TransferenciaResponse obtenerPorId(Long empresaId, Long transferenciaId) {
        Transferencia transferencia = buscarTransferencia(empresaId, transferenciaId);
        return transferenciaMapper.toResponse(transferencia);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransferenciaResponse> listarPorEmpresa(Long empresaId, FiltroDocumentoRequest filtro, Pageable pageable) {
        return transferenciaRepository.findAll(FiltrosDocumento.de(empresaId, filtro, CAMPOS, alcanceBodegas.visibles(empresaId)), FiltrosDocumento.recientes(pageable))
                .map(transferenciaMapper::toResponse);
    }

    // ── Metodos privados ─────────────────────────────────────────────────────

    /**
     * Resuelve contenedores segun politica configurada (FEFO/FIFO) para una linea POR_PRODUCTO.
     * Adquiere locks en orden ascendente por ID para evitar deadlocks.
     * Politica MANUAL no es compatible con POR_PRODUCTO (requiere POR_CONTENEDOR).
     */
    private List<TransferenciaContenedor> resolverContenedoresFEFO(
            Transferencia transferencia, TransferenciaLinea linea,
            Long empresaId, EstadoContenedor estadoEnTransito) {

        // Consultar politica de salida configurada
        ConfiguracionEmpresa configEmpresa = configuracionEmpresaService.obtenerEntidadOCrear(empresaId);
        String politica = configEmpresa.getPoliticaSalida();

        if ("MANUAL".equals(politica)) {
            throw new OperacionInvalidaException(
                    "Política MANUAL no es compatible con transferencia POR_PRODUCTO. "
                            + "Use tipo POR_CONTENEDOR o cambie la política de salida.");
        }

        // Obtener contenedores disponibles segun politica
        List<ContenedorStockProjection> disponibles = "FIFO".equals(politica)
                ? stockQueryService.obtenerContenedoresDisponiblesFIFO(
                        empresaId, linea.getProductoId(),
                        transferencia.getBodegaOrigen().getId(), linea.getUnidad().getId())
                : stockQueryService.obtenerContenedoresDisponiblesFEFO(
                        empresaId, linea.getProductoId(),
                        transferencia.getBodegaOrigen().getId(), linea.getUnidad().getId());

        // Convertir a formato PoliticaFEFO
        List<PoliticaFEFO.ContenedorConStock> contenedoresConStock = filtroVendible.filtrar(empresaId, disponibles).stream()
                .map(p -> new PoliticaFEFO.ContenedorConStock(
                        p.getContenedorId(), p.getFechaVencimiento(),
                        null, p.getCantidadDisponible()))
                .toList();

        // FIFO: respetar orden del query (creado_en ASC). FEFO: reordenar por vencimiento.
        List<PoliticaFEFO.AsignacionContenedor> asignaciones = "FIFO".equals(politica)
                ? politicaFEFO.seleccionarContenedoresEnOrden(contenedoresConStock, linea.getCantidadSolicitada())
                : politicaFEFO.seleccionarContenedores(contenedoresConStock, linea.getCantidadSolicitada());

        if (asignaciones.isEmpty()) {
            throw new OperacionInvalidaException("No hay contenedores disponibles para una de las líneas en la bodega "
                    + transferencia.getBodegaOrigen().getCodigo());
        }

        // Verificar que se cubre la cantidad total
        BigDecimal totalAsignado = asignaciones.stream()
                .map(PoliticaFEFO.AsignacionContenedor::cantidad)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalAsignado.compareTo(linea.getCantidadSolicitada()) < 0) {
            throw new StockInsuficienteException(
                    asignaciones.getFirst().contenedorId(),
                    linea.getCantidadSolicitada(), totalAsignado);
        }

        // Lock pesimista en orden ascendente por ID (previene deadlocks)
        List<Long> idsOrdenados = asignaciones.stream()
                .map(PoliticaFEFO.AsignacionContenedor::contenedorId)
                .sorted()
                .toList();

        for (Long id : idsOrdenados) {
            contenedorRepository.findByIdForUpdate(empresaId, id);
        }

        // Crear operaciones de salida y TransferenciaContenedor
        List<TransferenciaContenedor> resultado = new ArrayList<>();

        for (PoliticaFEFO.AsignacionContenedor asignacion : asignaciones) {
            Contenedor contenedor = contenedorRepository.findById(asignacion.contenedorId())
                    .orElseThrow(() -> new EntidadNoEncontradaException(
                            "Contenedor", asignacion.contenedorId()));

            // Validar stock disponible con lock adquirido
            guardia.exigir(new Ingreso(contenedor, contenedor.getUbicacion(), null, transferencia.getComentarios()));

            BigDecimal stockDisponible = stockQueryService.obtenerStockDisponible(
                    contenedor.getId());

            PoliticaDeduccionStock.ResultadoValidacion validacion = politicaDeduccionStock
                    .evaluar(contenedor.getEstado().getCodigo(),
                            stockDisponible, asignacion.cantidad());

            if (!validacion.valido()) {
                throw new StockInsuficienteException(
                        contenedor.getId(), asignacion.cantidad(), stockDisponible);
            }

            // Crear operacion SALIDA_TRANSFERENCIA
            Operacion opSalida = operacionService.crearOperacion(
                    contenedor,
                    TipoOperacionCodigo.SALIDA_TRANSFERENCIA,
                    asignacion.cantidad(),
                    "Despacho transferencia " + transferencia.getNumeroTransferencia(),
                    TipoReferencia.TRANSFERENCIA,
                    transferencia.getId(),
                    linea.getId());

            // Solo cambiar estado a EN_TRANSITO si el contenedor queda sin stock
            BigDecimal stockRestante = stockDisponible.subtract(asignacion.cantidad());
            if (stockRestante.compareTo(BigDecimal.ZERO) <= 0) {
                contenedor.setEstado(estadoEnTransito);
            }
            contenedorRepository.save(contenedor);

            TransferenciaContenedor tc = TransferenciaContenedor.builder()
                    .transferencia(transferencia)
                    .contenedor(contenedor)
                    .transferenciaLineaId(linea.getId())
                    .cantidad(asignacion.cantidad())
                    .operacionSalida(opSalida)
                    .build();
            resultado.add(tc);
        }

        return resultado;
    }

    /**
     * Despacha contenedores indicados explicitamente (POR_CONTENEDOR).
     * Cada linea debe tener un contenedorId asignado.
     * Locks en orden ascendente por ID para evitar deadlocks.
     */
    private void despacharContenedoresExplicitos(Transferencia transferencia, Long empresaId,
                                                  EstadoContenedor estadoEnTransito,
                                                  List<Long> contenedorIdsAfectados) {
        // Validar que todas las lineas tienen contenedorId
        for (TransferenciaLinea linea : transferencia.getLineas()) {
            if (linea.getContenedorId() == null) {
                throw new OperacionInvalidaException("Hay líneas sin contenedor, y el traslado por contenedor lo exige");
            }
        }

        // Recopilar IDs de contenedor y adquirir locks en orden ascendente
        List<Long> idsOrdenados = transferencia.getLineas().stream()
                .map(TransferenciaLinea::getContenedorId)
                .distinct()
                .sorted()
                .toList();

        for (Long id : idsOrdenados) {
            contenedorRepository.findByIdForUpdate(empresaId, id);
        }

        // Sin FiltroVendible a propósito: el standby retiene la venta, no el movimiento, y trasladar libera el stock.
        for (TransferenciaLinea linea : transferencia.getLineas()) {
            Contenedor contenedor = contenedorRepository.findById(linea.getContenedorId())
                    .filter(c -> c.getEmpresa().getId().equals(empresaId))
                    .orElseThrow(() -> new EntidadNoEncontradaException(
                            "Contenedor", linea.getContenedorId()));

            // Validar que el contenedor pertenece a la bodega origen
            if (!contenedor.getBodega().getId().equals(transferencia.getBodegaOrigen().getId())) {
                throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras() + " no está en la bodega de origen "
                        + transferencia.getBodegaOrigen().getCodigo());
            }

            // Validar que el contenedor coincide con producto y unidad de la linea
            if (!contenedor.getProductoId().equals(linea.getProductoId())) {
                throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras() + " es de otro producto: no coincide con producto de la línea");
            }
            if (!contenedor.getUnidad().getId().equals(linea.getUnidad().getId())) {
                throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras() + " está en otra unidad: no coincide con unidad de la línea");
            }

            BigDecimal stockDisponible = stockQueryService.obtenerStockDisponible(
                    contenedor.getId());

            PoliticaDeduccionStock.ResultadoValidacion validacion = politicaDeduccionStock
                    .evaluar(contenedor.getEstado().getCodigo(),
                            stockDisponible, linea.getCantidadSolicitada());

            if (!validacion.valido()) {
                throw new StockInsuficienteException(
                        contenedor.getId(), linea.getCantidadSolicitada(), stockDisponible);
            }

            Operacion opSalida = operacionService.crearOperacion(
                    contenedor,
                    TipoOperacionCodigo.SALIDA_TRANSFERENCIA,
                    linea.getCantidadSolicitada(),
                    "Despacho transferencia " + transferencia.getNumeroTransferencia(),
                    TipoReferencia.TRANSFERENCIA,
                    transferencia.getId(),
                    linea.getId());

            // Solo cambiar estado a EN_TRANSITO si el contenedor queda sin stock
            BigDecimal stockRestante = stockDisponible.subtract(linea.getCantidadSolicitada());
            if (stockRestante.compareTo(BigDecimal.ZERO) <= 0) {
                contenedor.setEstado(estadoEnTransito);
            }
            contenedorRepository.save(contenedor);

            TransferenciaContenedor tc = TransferenciaContenedor.builder()
                    .transferencia(transferencia)
                    .contenedor(contenedor)
                    .transferenciaLineaId(linea.getId())
                    .cantidad(linea.getCantidadSolicitada())
                    .operacionSalida(opSalida)
                    .build();
            transferencia.getContenedores().add(tc);

            contenedorIdsAfectados.add(contenedor.getId());
            linea.setCantidadDespachada(linea.getCantidadSolicitada());
        }
    }

    private void actualizarCantidadRecibidaEnLinea(Transferencia transferencia,
                                                    Long transferenciaLineaId,
                                                    Long productoId,
                                                    BigDecimal cantidadRecibida) {
        // Buscar primero por lineaId exacto, fallback a productoId para datos legacy
        TransferenciaLinea linea = null;
        if (transferenciaLineaId != null) {
            linea = transferencia.getLineas().stream()
                    .filter(l -> l.getId().equals(transferenciaLineaId))
                    .findFirst()
                    .orElse(null);
        }
        if (linea == null) {
            linea = transferencia.getLineas().stream()
                    .filter(l -> l.getProductoId().equals(productoId))
                    .findFirst()
                    .orElse(null);
        }
        if (linea != null) {
            linea.setCantidadRecibida(linea.getCantidadRecibida().add(cantidadRecibida));
        }
    }

    private void validarYTransicionar(Transferencia transferencia,
                                       EstadoTransferenciaCodigo nuevoEstado) {
        EstadoTransferenciaCodigo estadoActual = EstadoTransferenciaCodigo.valueOf(
                transferencia.getEstadoTransferencia().getCodigo());

        if (!validadorEstado.esTransicionValida(estadoActual, nuevoEstado)) {
            throw new EstadoTransferenciaException(
                    estadoActual.getCodigo(), nuevoEstado.getCodigo());
        }

        EstadoTransferencia estado = buscarEstadoTransferencia(nuevoEstado);
        transferencia.setEstadoTransferencia(estado);
    }

    private static List<ProductoAdapter.Referencia> referencias(List<TransferenciaLineaRequest> lineas) {
        return lineas.stream()
                .map(l -> new ProductoAdapter.Referencia(l.productoId(), l.unidadId()))
                .toList();
    }

    private void agregarLineas(Long empresaId, Transferencia transferencia, List<TransferenciaLineaRequest> lineas) {
        for (TransferenciaLineaRequest lineaReq : lineas) {
            Unidad unidad = unidades.buscar(empresaId, lineaReq.unidadId())
                    .filter(u -> u.getEmpresa().getId().equals(empresaId))
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", lineaReq.unidadId()));

            transferencia.getLineas().add(TransferenciaLinea.builder()
                    .transferencia(transferencia)
                    .productoId(lineaReq.productoId())
                    .unidad(unidad)
                    .contenedorId(lineaReq.contenedorId())
                    .cantidadSolicitada(lineaReq.cantidadSolicitada())
                    .build());
        }
    }

    private Transferencia buscarParaModificar(Long empresaId, Long transferenciaId) {
        transferenciaRepository.bloquear(empresaId, transferenciaId);
        return buscarTransferencia(empresaId, transferenciaId);
    }

    private Transferencia buscarTransferencia(Long empresaId, Long transferenciaId) {
        return transferenciaRepository.findById(transferenciaId)
                .filter(t -> t.getEmpresa().getId().equals(empresaId))
                .filter(t -> Boolean.TRUE.equals(t.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException(
                        "Transferencia", transferenciaId));
    }

    private Empresa buscarEmpresa(Long empresaId) {
        return empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));
    }

    private Bodega buscarBodega(Long empresaId, Long bodegaId) {
        return bodegaRepository.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
    }

    private EstadoTransferencia buscarEstadoTransferencia(EstadoTransferenciaCodigo codigo) {
        return estadoTransferenciaRepository.findByCodigo(codigo.getCodigo())
                .orElseThrow(() -> new OperacionInvalidaException(
                        "Estado transferencia no encontrado: " + codigo.getCodigo()));
    }
}
