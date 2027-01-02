package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.repository.FiltrosDocumento;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import com.exodia.inventario.aplicacion.comando.ingreso.GuardiaIngreso;
import com.exodia.inventario.aplicacion.comando.ingreso.Ingreso;
import com.exodia.inventario.aplicacion.comando.almacen.UbicacionesDeBodega;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.enums.UbicacionPorDefecto;
import com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto;
import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.aplicacion.comando.LoteService;
import com.exodia.inventario.aplicacion.comando.MermaService;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.RecepcionService;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.comando.RespaldoService;
import com.exodia.inventario.aplicacion.comando.VerificadorCodigoLibre;
import com.exodia.inventario.aplicacion.comando.costeo.ClasificadorOrigenCosto;
import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.comando.costeo.DatosValoracion;
import com.exodia.inventario.aplicacion.comando.costeo.Reparto;
import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.infraestructura.integracion.TerceroAdapter;
import com.exodia.inventario.aplicacion.comando.origen.OrigenRecepcion;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.domain.enums.EstadoContenedorCodigo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.evento.InventarioRecibidoEvent;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.EstadoContenedor;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.modelo.recepcion.Recepcion;
import com.exodia.inventario.domain.modelo.recepcion.RecepcionLinea;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.request.RecepcionLineaRequest;
import com.exodia.inventario.interfaz.dto.response.RecepcionResponse;
import com.exodia.inventario.interfaz.mapper.RecepcionMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.EstadoContenedorRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.aplicacion.comando.unidad.LocalizadorUnidad;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.recepcion.RecepcionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecepcionServiceImpl implements RecepcionService {

    private static final FiltrosDocumento.Campos CAMPOS = new FiltrosDocumento.Campos(
            "numeroRecepcion", "creadoEn", r -> r.get("estado"), List.of("bodega"));

    private static final OrigenRecepcion SIN_ORIGEN = () -> null;

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final BloqueoProducto bloqueoProducto;
    private final RecepcionRepository recepcionRepository;
    private final EmpresaRepository empresaRepository;
    private final BodegaRepository bodegaRepository;
    private final UbicacionRepository ubicacionRepository;
    private final LocalizadorUnidad unidades;
    private final ContenedorRepository contenedorRepository;
    private final EstadoContenedorRepository estadoContenedorRepository;
    private final OperacionService operacionService;
    private final BarcodeService barcodeService;
    private final com.exodia.inventario.aplicacion.comando.AsignadorSscc asignadorSscc;
    private final LoteService loteService;
    private final MermaService mermaService;
    private final com.exodia.inventario.aplicacion.comando.CodigosReservados codigosReservados;
    private final ProductoAdapter productoAdapter;
    private final List<OrigenRecepcion> origenes;
    private final RecepcionMapper recepcionMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final CosteoService costeo;
    private final RespaldoService respaldos;
    private final TerceroAdapter terceros;
    private final ClasificadorOrigenCosto clasificador;
    private final VerificadorCodigoLibre codigos;
    private final ConfiguracionEmpresaService configuracionEmpresa;
    private final UbicacionesDeBodega ubicacionesDeBodega;
    private final GuardiaIngreso guardia;

    @Override
    @Transactional
    public RecepcionResponse crear(Long empresaId, String claveComando, CrearRecepcionRequest pedido) {
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Bodega bodega = bodegaRepository.findById(pedido.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", pedido.bodegaId()));

        TipoRecepcion tipoRecepcion = TipoRecepcion.valueOf(pedido.tipoRecepcion());
        OrigenRecepcion origen = origenDe(tipoRecepcion);
        bloqueoProducto.exigirLibre(empresaId,
                pedido.lineas().stream().map(RecepcionLineaRequest::productoId).toList());
        CrearRecepcionRequest request = origen.normalizar(empresaId, pedido);
        OrigenRecepcion.Preparacion preparacion = origen.preparar(empresaId, request);
        Long proveedorRecepcion = preparacion.proveedorId();

        var proveedores = new java.util.HashSet<Long>();
        if (proveedorRecepcion != null) proveedores.add(proveedorRecepcion);
        for (var linea : request.lineas()) {
            if (linea.proveedorId() != null) proveedores.add(linea.proveedorId());
        }
        productoAdapter.verificar(empresaId, request.lineas().stream()
                .map(l -> new ProductoAdapter.Referencia(l.productoId(), l.unidadId(), true,
                        l.numeroLote() != null && !l.numeroLote().isBlank(), l.fechaVencimiento() != null))
                .toList(), proveedores);

        EstadoContenedor estadoDisponible = estadoContenedorRepository
                .findByCodigo(EstadoContenedorCodigo.DISPONIBLE.getCodigo())
                .orElseThrow(() -> new OperacionInvalidaException(
                        "Estado DISPONIBLE no encontrado en catálogo"));

        Map<Long, TerceroAdapter.Tercero> fichas = new HashMap<>();
        var porDescribir = new java.util.HashSet<>(proveedores);
        if (preparacion.clienteId() != null) porDescribir.add(preparacion.clienteId());
        porDescribir.forEach(id -> terceros.describir(empresaId, id).ifPresent(t -> fichas.put(id, t)));

        String numeroRecepcion = generarNumeroRecepcion(empresaId);

        Recepcion recepcion = Recepcion.builder()
                .empresa(empresa)
                .numeroRecepcion(numeroRecepcion)
                .bodega(bodega)
                .tipoRecepcion(tipoRecepcion)
                .referenciaOrigenId(request.referenciaOrigenId())
                .proveedorId(proveedorRecepcion)
                .comentarios(request.comentarios())
                .build();

        recepcion = recepcionRepository.save(recepcion);

        request.lineas().stream()
                .filter(l -> l.codigoBarras() != null && !Boolean.TRUE.equals(l.codigoNuevo()))
                .map(RecepcionLineaRequest::codigoBarras).sorted()
                .forEach(c -> contenedorRepository.findByEmpresaIdAndCodigoBarras(empresaId, c)
                        .ifPresent(x -> contenedorRepository.findByIdForUpdate(empresaId, x.getId())));
        costeo.bloquear(empresaId, request.lineas().stream().map(RecepcionLineaRequest::productoId).toList());

        List<PorValorizar> porValorizar = new ArrayList<>();
        List<Long> contenedorIds = new ArrayList<>();
        List<Long> productoIds = new ArrayList<>();
        AtomicInteger lineaNum = new AtomicInteger(0);

        for (RecepcionLineaRequest lineaReq : request.lineas()) {
            lineaNum.incrementAndGet();
            RecepcionLinea linea = procesarLinea(
                    recepcion, empresa, bodega, estadoDisponible, lineaReq, preparacion,
                    origen.tipoOperacion(), fichas,
                    request.documento() == null ? null : request.documento().tipo(), porValorizar);
            origen.alIngresar(empresaId, linea.getOperacion(), request);
            recepcion.getLineas().add(linea);
            contenedorIds.add(linea.getContenedor().getId());
            productoIds.add(lineaReq.productoId());
        }

        recepcion = recepcionRepository.save(recepcion);

        log.info("Recepcion {} creada con {} lineas en bodega {} para empresa {}",
                numeroRecepcion, request.lineas().size(), bodega.getCodigo(), empresaId);

        respaldos.registrar(empresaId, ReferenciaRespaldo.RECEPCION, recepcion.getId(), request.documento(), null);

        valorizar(porValorizar, origen.confirmar(empresaId, claveComando, request, proveedorRecepcion),
                recepcion.getNumeroRecepcion());

        eventPublisher.publishEvent(new InventarioRecibidoEvent(
                recepcion.getId(), empresaId, bodega.getId(),
                contenedorIds, productoIds.stream().distinct().toList(), request.lineas().size()));

        return recepcionMapper.toResponse(recepcion);
    }

    @Override
    @Transactional(readOnly = true)
    public RecepcionResponse obtenerPorId(Long empresaId, Long recepcionId) {
        Recepcion recepcion = recepcionRepository.findById(recepcionId)
                .filter(r -> r.getEmpresa().getId().equals(empresaId))
                .filter(r -> Boolean.TRUE.equals(r.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Recepción", recepcionId));
        return recepcionMapper.toResponse(recepcion);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecepcionResponse> listarPorEmpresa(Long empresaId, FiltroDocumentoRequest filtro, Pageable pageable) {
        return recepcionRepository.findAll(FiltrosDocumento.de(empresaId, filtro, CAMPOS, alcanceBodegas.visibles(empresaId)), FiltrosDocumento.recientes(pageable))
                .map(recepcionMapper::toResponse);
    }

    private RecepcionLinea procesarLinea(Recepcion recepcion, Empresa empresa, Bodega bodega,
                                         EstadoContenedor estadoDisponible,
                                         RecepcionLineaRequest lineaReq, OrigenRecepcion.Preparacion preparacion,
                                         TipoOperacionCodigo tipoOperacion,
                                         Map<Long, TerceroAdapter.Tercero> fichas,
                                         String documentoTipo, List<PorValorizar> porValorizar) {

        Unidad unidad = unidades.buscar(empresa.getId(), lineaReq.unidadId())
                .filter(u -> u.getEmpresa().getId().equals(empresa.getId()))
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", lineaReq.unidadId()));

        boolean enCuarentena = preparacion.enCuarentena().contains(lineaReq.productoId());
        Ubicacion ubicacion = enCuarentena ? cuarentenaDe(bodega, lineaReq.ubicacionId())
                : destinoDe(bodega, lineaReq.ubicacionId());
        String motivoIngreso = enCuarentena && (recepcion.getComentarios() == null || recepcion.getComentarios().isBlank())
                ? "Inspección de recepción" : recepcion.getComentarios();

        Long proveedorId = lineaReq.proveedorId() != null ? lineaReq.proveedorId() : preparacion.proveedorId();
        BigDecimal precioUnitario = lineaReq.precioUnitario() != null
                ? lineaReq.precioUnitario() : BigDecimal.ZERO;
        BigDecimal precioOrigen = preparacion.costos().get(lineaReq.productoId());
        if (precioOrigen != null && (preparacion.costoObligatorio() || precioUnitario.signum() == 0)) {
            precioUnitario = precioOrigen;
        }
        BigDecimal cantidadMerma = lineaReq.cantidadMerma() != null
                ? lineaReq.cantidadMerma() : BigDecimal.ZERO;
        if (enCuarentena && cantidadMerma.signum() > 0) {
            throw new OperacionInvalidaException("Lo que va a inspección no lleva merma al recibir: se rechaza en el acta");
        }
        if (lineaReq.cantidadMerma() == null && Boolean.TRUE.equals(lineaReq.aplicarMermaSugerida()) && !enCuarentena) {
            cantidadMerma = mermaService.sugerir(empresa.getId(), lineaReq.productoId(), bodega.getId(),
                    lineaReq.cantidad());
        }

        if (cantidadMerma.compareTo(lineaReq.cantidad()) > 0) {
            throw new OperacionInvalidaException("La merma " + cantidadMerma.toPlainString() + " supera la cantidad recibida "
                    + lineaReq.cantidad().toPlainString() + " de " + nombreProducto(empresa.getId(), lineaReq.productoId()));
        }

        Long consignanteId = recepcion.getTipoRecepcion() == TipoRecepcion.CONSIGNACION
                ? preparacion.proveedorId() : preparacion.consignantes().get(lineaReq.productoId());
        if (consignanteId != null) {
            proveedorId = consignanteId;
            precioUnitario = BigDecimal.ZERO;
        }

        Lote lote = null;
        if (lineaReq.numeroLote() != null && !lineaReq.numeroLote().isBlank()) {
            lote = loteService.buscarOCrear(empresa.getId(), lineaReq.productoId(),
                    lineaReq.numeroLote(), lineaReq.fechaVencimiento(), proveedorId);
        }

        Contenedor contenedor;
        boolean barcodeGenerado;
        boolean barcodeReutilizado;

        boolean conCodigo = lineaReq.codigoBarras() != null && !lineaReq.codigoBarras().isBlank();
        boolean preimpreso = conCodigo && codigosReservados.sinUsar(empresa.getId(), lineaReq.codigoBarras());
        boolean codigoNuevo = preimpreso || Boolean.TRUE.equals(lineaReq.codigoNuevo());
        if (codigoNuevo && !conCodigo) {
            throw new OperacionInvalidaException("codigoNuevo requiere codigoBarras");
        }
        if (conCodigo && !codigoNuevo) {
            if (enCuarentena) {
                throw new OperacionInvalidaException("Lo que va a inspección entra en un contenedor nuevo");
            }
            if (Boolean.FALSE.equals(configuracionEmpresa.obtenerEntidadOCrear(empresa.getId()).getReusarCodigo())) {
                throw new OperacionInvalidaException(
                        "La empresa no permite reutilizar códigos de barras: deje la línea sin código");
            }
            contenedor = contenedorRepository
                    .findByEmpresaIdAndCodigoBarras(empresa.getId(), lineaReq.codigoBarras())
                    .orElseThrow(() -> new OperacionInvalidaException(
                            "No se encontró el contenedor con el código de barras " + lineaReq.codigoBarras()));

            if (!contenedor.getProductoId().equals(lineaReq.productoId())) {
                throw new OperacionInvalidaException("El contenedor " + lineaReq.codigoBarras() + " es de otro producto");
            }
            if (!contenedor.getUnidad().getId().equals(lineaReq.unidadId())) {
                throw new OperacionInvalidaException("El contenedor " + lineaReq.codigoBarras() + " está en " + contenedor.getUnidad().getNombre()
                        + ", no en la unidad indicada");
            }
            if (!contenedor.getUbicacion().getId().equals(ubicacion.getId())) {
                throw new OperacionInvalidaException("El contenedor " + lineaReq.codigoBarras() + " está en la ubicación "
                        + contenedor.getUbicacion().getCodigo() + ", no en " + ubicacion.getCodigo());
            }
            if (!java.util.Objects.equals(contenedor.getConsignanteId(), consignanteId)) {
                throw new OperacionInvalidaException("El contenedor " + lineaReq.codigoBarras()
                        + " tiene otro propietario: lo propio y lo consignado no se mezclan");
            }
            if (proveedorId != null && contenedor.getProveedorId() != null
                    && !contenedor.getProveedorId().equals(proveedorId)) {
                throw new OperacionInvalidaException("El contenedor " + lineaReq.codigoBarras() + " es de otro proveedor");
            }
            if (precioUnitario.compareTo(BigDecimal.ZERO) > 0
                    && contenedor.getPrecioUnitario().compareTo(BigDecimal.ZERO) > 0
                    && contenedor.getPrecioUnitario().compareTo(precioUnitario) != 0) {
                throw new OperacionInvalidaException(String.format(
                        "Contenedor %s tiene precio %s, no coincide con precio %s",
                        lineaReq.codigoBarras(), contenedor.getPrecioUnitario(), precioUnitario));
            }
            if (lineaReq.numeroLote() != null && !lineaReq.numeroLote().isBlank()
                    && contenedor.getNumeroLote() != null
                    && !contenedor.getNumeroLote().equals(lineaReq.numeroLote())) {
                throw new OperacionInvalidaException(String.format(
                        "Contenedor %s tiene lote '%s', no coincide con lote '%s'",
                        lineaReq.codigoBarras(), contenedor.getNumeroLote(), lineaReq.numeroLote()));
            }
            if (lineaReq.fechaVencimiento() != null
                    && contenedor.getFechaVencimiento() != null
                    && !contenedor.getFechaVencimiento().equals(lineaReq.fechaVencimiento())) {
                throw new OperacionInvalidaException(String.format(
                        "Contenedor %s tiene vencimiento %s, no coincide con %s",
                        lineaReq.codigoBarras(), contenedor.getFechaVencimiento(), lineaReq.fechaVencimiento()));
            }

            guardia.exigir(new Ingreso(contenedor, null, ubicacion, recepcion.getComentarios()));
            barcodeGenerado = false;
            barcodeReutilizado = true;
        } else {
            String barcode = codigoNuevo ? validarCodigoPropio(empresa.getId(), lineaReq.codigoBarras())
                    : barcodeService.generarBarcode(empresa.getId());
            contenedor = Contenedor.builder()
                    .empresa(empresa)
                    .codigoBarras(barcode)
                    .productoId(lineaReq.productoId())
                    .proveedorId(proveedorId)
                    .consignanteId(consignanteId)
                    .unidad(unidad)
                    .bodega(bodega)
                    .ubicacion(ubicacion)
                    .precioUnitario(precioUnitario)
                    .lote(lote)
                    .numeroLote(lineaReq.numeroLote())
                    .fechaVencimiento(lineaReq.fechaVencimiento() != null || lote == null
                            ? lineaReq.fechaVencimiento() : lote.getFechaVencimiento())
                    .numeroSerie(lineaReq.numeroSerie())
                    .marcaId(lineaReq.marcaId())
                    .origenId(lineaReq.origenId())
                    .paisOrigenCodigo(lineaReq.paisOrigenCodigo())
                    .infoGarantia(lineaReq.infoGarantia())
                    .estado(enCuarentena ? estado(EstadoContenedorCodigo.CUARENTENA) : estadoDisponible)
                    .build();
            guardia.exigir(new Ingreso(contenedor, null, ubicacion, motivoIngreso));
            asignadorSscc.asignar(contenedor);
            contenedor = contenedorRepository.save(contenedor);
            barcodeGenerado = !codigoNuevo;
            barcodeReutilizado = false;
        }

        // En una devolucion la contraparte es el cliente; en el resto, el proveedor.
        Long terceroId = preparacion.clienteId() != null ? preparacion.clienteId() : proveedorId;
        TerceroAdapter.Tercero tercero = terceroId == null ? null : fichas.get(terceroId);
        BigDecimal costo = precioUnitario.signum() > 0 ? precioUnitario : contenedor.getPrecioUnitario();

        Operacion operacion = operacionService.crearSinValorizar(
                contenedor,
                tipoOperacion,
                lineaReq.cantidad(),
                "Recepción " + recepcion.getNumeroRecepcion(),
                TipoReferencia.RECEPCION,
                recepcion.getId());
        porValorizar.add(new PorValorizar(operacion, tipoOperacion, lineaReq.productoId(), lineaReq.cantidad(),
                cantidadMerma, contenedor, new DatosValoracion(costo, null,
                        clasificador.clasificar(recepcion.getTipoRecepcion(), documentoTipo, tercero),
                        terceroId, tercero == null ? null : tercero.nombre(),
                        tercero == null ? null : tercero.codigoPais())));

        return RecepcionLinea.builder()
                .recepcion(recepcion)
                .contenedor(contenedor)
                .productoId(lineaReq.productoId())
                .unidad(unidad)
                .ubicacion(ubicacion)
                .cantidad(lineaReq.cantidad())
                .precioUnitario(precioUnitario)
                .numeroLote(lineaReq.numeroLote())
                .fechaVencimiento(lineaReq.fechaVencimiento())
                .barcodeGenerado(barcodeGenerado)
                .barcodeReutilizado(barcodeReutilizado)
                .operacion(operacion)
                .cantidadMerma(cantidadMerma)
                .build();
    }

    private record PorValorizar(Operacion operacion, TipoOperacionCodigo tipo, Long productoId, BigDecimal cantidad,
                                BigDecimal merma, Contenedor contenedor, DatosValoracion datos) {}

    /** Tras avisar al origen, que puede fijar el importe; la merma sale después, ya con el costo en el promedio. */
    private void valorizar(List<PorValorizar> lineas, Map<Long, BigDecimal> importes, String numero) {
        var repartidos = Reparto.porCantidad(importes, lineas.stream()
                .map(l -> new Reparto.Parte(l.productoId(), l.cantidad())).toList());
        for (int i = 0; i < lineas.size(); i++) {
            PorValorizar linea = lineas.get(i);
            Operacion operacion = linea.operacion();
            costeo.valorizar(operacion, linea.tipo(), linea.cantidad(),
                    repartidos.get(i) == null ? linea.datos() : linea.datos().conImporte(repartidos.get(i)),
                    RelojInventario.fecha(operacion.getFechaOperacion()));
            if (linea.merma().signum() > 0) {
                mermaService.registrarAutomaticaEnRecepcion(operacion.getEmpresa().getId(),
                        linea.contenedor().getId(), linea.merma(), "Recepción " + numero);
            }
        }
    }

    private Ubicacion destinoDe(Bodega bodega, Long ubicacionId) {
        if (ubicacionId == null) {
            Ubicacion recibo = ubicacionesDeBodega.elegir(bodega.getId(), UbicacionPorDefecto.RECIBO).efectiva();
            if (recibo == null) {
                throw new OperacionInvalidaException("La bodega " + bodega.getCodigo()
                        + " no tiene ubicación de recibo: indica ubicacionId");
            }
            return recibo;
        }
        return ubicacionRepository.findById(ubicacionId)
                .filter(u -> u.getBodega().getId().equals(bodega.getId()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicación", ubicacionId));
    }

    private Ubicacion cuarentenaDe(Bodega bodega, Long ubicacionId) {
        if (ubicacionId == null) {
            Ubicacion defecto = ubicacionesDeBodega.elegir(bodega.getId(), UbicacionPorDefecto.CUARENTENA).efectiva();
            if (defecto == null) {
                throw new OperacionInvalidaException("La bodega " + bodega.getCodigo()
                        + " no tiene zona de cuarentena y lo recibido requiere inspección: créala o recibe en otra bodega");
            }
            return defecto;
        }
        Ubicacion pedida = destinoDe(bodega, ubicacionId);
        if (pedida.getTipoZona() != TipoZona.CUARENTENA) {
            throw new OperacionInvalidaException("Lo que va a inspección entra en una ubicación de cuarentena, no en "
                    + pedida.getCodigo());
        }
        return pedida;
    }

    private EstadoContenedor estado(EstadoContenedorCodigo codigo) {
        return estadoContenedorRepository.findByCodigo(codigo.getCodigo())
                .orElseThrow(() -> new OperacionInvalidaException("Estado de contenedor no encontrado: " + codigo));
    }

    private String nombreProducto(Long empresaId, Long productoId) {
        var ficha = productoAdapter.describir(empresaId, java.util.Set.of(productoId)).get(productoId);
        return ficha == null ? "el producto" : ficha.sku() + " · " + ficha.nombre();
    }

    private String validarCodigoPropio(Long empresaId, String codigo) {
        String prefijo = configuracionEmpresa.obtenerEntidadOCrear(empresaId).getBarcodePrefijo();
        if (!codigo.matches("[\\x21-\\x7E]{1,100}")) {
            throw new OperacionInvalidaException("El código de barras solo admite caracteres imprimibles sin espacios");
        }
        if (codigo.startsWith(prefijo) && !codigosReservados.sinUsar(empresaId, codigo)) {
            throw new OperacionInvalidaException("El prefijo " + prefijo + " queda reservado a los códigos generados");
        }
        codigos.exigirLibreParaContenedor(empresaId, codigo);
        return codigo;
    }

    private String generarNumeroRecepcion(Long empresaId) {
        return barcodeService.generarBarcode(empresaId, "REC");
    }

    private OrigenRecepcion origenDe(TipoRecepcion tipo) {
        return origenes.stream().filter(o -> o.tipo() == tipo).findFirst().orElse(SIN_ORIGEN);
    }
}
