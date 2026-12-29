package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.merma.LimitesMerma;
import com.exodia.inventario.aplicacion.comando.merma.ApartadosPendientes;
import com.exodia.inventario.aplicacion.comando.merma.LocalizadorContenedor;
import com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen;
import com.exodia.inventario.exception.ApartadoRequeridoException;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.domain.politica.PoliticaOrdenSalida;
import com.exodia.inventario.interfaz.dto.request.CrearMermaPorProductoRequest;
import com.exodia.inventario.interfaz.dto.response.MermaPorProductoResponse;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import com.exodia.inventario.aplicacion.comando.MermaService;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.domain.enums.MotivoMermaCodigo;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.evento.MermaRegistradaEvent;
import com.exodia.inventario.domain.enums.TipoMerma;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.modelo.extension.ConfigMerma;
import com.exodia.inventario.domain.modelo.extension.RegistroMerma;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.CrearMermaRequest;
import com.exodia.inventario.interfaz.dto.response.MermaResponse;
import com.exodia.inventario.interfaz.mapper.MermaMapper;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.extension.RegistroMermaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class MermaServiceImpl implements MermaService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final RegistroMermaRepository registroMermaRepository;
    private final ContenedorRepository contenedorRepository;
    private final LimitesMerma limites;
    private final ApartadosPendientes apartados;
    private final CatalogoTiposAlmacen catalogo;
    private final LocalizadorContenedor localizador;
    private final BodegaRepository bodegaRepository;
    private final ConfiguracionEmpresaService configuracionEmpresaService;
    private final List<PoliticaOrdenSalida> ordenes;
    private final OperacionService operacionService;
    private final StockQueryService stockQueryService;
    private final PoliticaDeduccionStock politicaDeduccionStock;
    private final MermaMapper mermaMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final com.exodia.inventario.aplicacion.comando.RespaldoService respaldos;
    private final com.exodia.inventario.domain.politica.EstrategiaMermaSugerida mermaSugerida;

    @Override
    @Transactional
    public MermaResponse registrar(Long empresaId, CrearMermaRequest request) {
        MermaResponse merma = registrarMerma(
                empresaId,
                localizador.id(empresaId, request.contenedorId(), request.codigoBarras()),
                request.cantidadMerma(),
                request.motivoCodigo(),
                request.comentarios(),
                TipoMerma.MANUAL,
                MotivoMermaCodigo.OTRO,
                "Merma manual");
        respaldos.registrar(empresaId, com.exodia.inventario.domain.enums.ReferenciaRespaldo.MERMA,
                merma.id(), request.documento(), request.terceroId());
        return merma;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal sugerir(Long empresaId, Long productoId, Long bodegaId, BigDecimal cantidad) {
        return mermaSugerida.sugerir(limites.aplicable(empresaId, productoId, bodegaId), cantidad);
    }

    @Override
    @Transactional
    public MermaPorProductoResponse registrarPorProducto(Long empresaId, CrearMermaPorProductoRequest request) {
        boolean simular = Boolean.TRUE.equals(request.simular());
        bodegaRepository.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));
        String politica = configuracionEmpresaService.obtenerEntidadOCrear(empresaId).getPoliticaSalida();
        PoliticaOrdenSalida orden = ordenes.stream()
                .filter(o -> o.codigo().equals("FIFO".equals(politica) ? "FIFO" : "FEFO"))
                .findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("Política de salida no admitida: " + politica));

        List<Long> ids = stockQueryService.obtenerContenedoresDisponiblesFEFO(
                        empresaId, request.productoId(), request.bodegaId(), request.unidadId()).stream()
                .map(ContenedorStockProjection::getContenedorId)
                .sorted()
                .toList();
        // Se bloquea por id antes de leer saldos para que dos salidas no se crucen.
        List<Contenedor> candidatos = ids.stream()
                .map(id -> (simular ? contenedorRepository.findById(id) : contenedorRepository.findByIdForUpdate(id))
                        .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id)))
                .filter(c -> deLoPedido(c, request))
                .sorted(orden.orden())
                .toList();
        boolean exigeApartar = catalogo.mermaExigeApartar(empresaId);

        var disponibles = new LinkedHashMap<Contenedor, BigDecimal>();
        for (Contenedor contenedor : candidatos) {
            BigDecimal disponible = stockQueryService.obtenerStockDisponible(contenedor.getId());
            if (exigeApartar) {
                disponible = disponible.min(apartados.de(contenedor.getId()));
            }
            if (disponible.signum() > 0) {
                disponibles.put(contenedor, disponible);
            }
        }
        BigDecimal total = disponibles.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(request.cantidad()) < 0) {
            if (exigeApartar) {
                throw new ApartadoRequeridoException();
            }
            throw new StockInsuficienteException(request.productoId(), request.cantidad(), total);
        }
        // Lo apartado ya pasó los límites al apartarse.
        ConfigMerma configMerma = exigeApartar
                ? limites.aplicable(empresaId, request.productoId(), request.bodegaId())
                : limites.validar(empresaId, request.productoId(), request.bodegaId(), request.cantidad(), total);
        MotivoMermaCodigo motivo = request.motivoCodigo() != null ? request.motivoCodigo() : MotivoMermaCodigo.OTRO;

        var asignaciones = new ArrayList<MermaPorProductoResponse.Asignacion>();
        BigDecimal restante = request.cantidad();
        for (var entrada : disponibles.entrySet()) {
            if (restante.signum() == 0) break;
            Contenedor contenedor = entrada.getKey();
            BigDecimal parte = restante.min(entrada.getValue());
            restante = restante.subtract(parte);
            if (!simular) apartados.darDeBaja(contenedor.getId(), parte);
            Long mermaId = simular ? null : aplicar(contenedor, parte, configMerma,
                    tipo(configMerma, TipoMerma.MANUAL), motivo, request.comentarios(), "Merma por producto").getId();
            asignaciones.add(new MermaPorProductoResponse.Asignacion(contenedor.getId(), contenedor.getCodigoBarras(),
                    entrada.getValue(), parte, mermaId));
        }
        return new MermaPorProductoResponse(simular, request.productoId(), request.bodegaId(), request.unidadId(),
                request.cantidad(), asignaciones);
    }

    @Override
    @Transactional
    public MermaResponse registrarAutomaticaEnRecepcion(Long empresaId,
                                                        Long contenedorId,
                                                        BigDecimal cantidadMerma,
                                                        String comentarios) {
        return registrarMerma(
                empresaId,
                contenedorId,
                cantidadMerma,
                null,
                comentarios,
                TipoMerma.AUTOMATICA,
                MotivoMermaCodigo.RECEPCION,
                "Merma automática en recepción");
    }

    @Override
    @Transactional(readOnly = true)
    public MermaResponse obtenerPorId(Long empresaId, Long mermaId) {
        RegistroMerma registro = registroMermaRepository.findById(mermaId)
                .filter(r -> r.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("RegistroMerma", mermaId));
        return mermaMapper.toResponse(registro);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MermaResponse> listarPorEmpresa(Long empresaId, Pageable pageable) {
        var visibles = alcanceBodegas.visibles(empresaId);
        var pagina = visibles.isEmpty() ? registroMermaRepository.findByEmpresaId(empresaId, pageable)
                : registroMermaRepository.findByEmpresaIdEnBodegas(empresaId, visibles, pageable);
        return pagina.map(mermaMapper::toResponse);
    }

    private MermaResponse registrarMerma(Long empresaId,
                                         Long contenedorId,
                                         BigDecimal cantidadMerma,
                                         MotivoMermaCodigo motivoSolicitado,
                                         String comentarios,
                                         TipoMerma tipoMermaPorDefecto,
                                         MotivoMermaCodigo motivoPorDefecto,
                                         String descripcionOperacion) {
        if (cantidadMerma == null || cantidadMerma.compareTo(BigDecimal.ZERO) <= 0) {
            throw new OperacionInvalidaException(
                    "La cantidad de merma debe ser mayor a cero");
        }

        Contenedor contenedor = contenedorRepository.findByIdForUpdate(contenedorId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", contenedorId));

        BigDecimal stockDisponible = stockQueryService.obtenerStockDisponible(contenedor.getId());

        PoliticaDeduccionStock.ResultadoValidacion resultado = politicaDeduccionStock.evaluar(
                contenedor.getEstado().getCodigo(), stockDisponible, cantidadMerma);

        if (!resultado.valido()) {
            throw new StockInsuficienteException(
                    contenedor.getId(), cantidadMerma, stockDisponible);
        }

        Long bodegaId = contenedor.getBodega() != null ? contenedor.getBodega().getId() : null;
        BigDecimal apartado = apartados.de(contenedor.getId());
        boolean yaApartado = apartado.compareTo(cantidadMerma) >= 0;
        if (tipoMermaPorDefecto == TipoMerma.MANUAL && !yaApartado && catalogo.mermaExigeApartar(empresaId)) {
            throw new ApartadoRequeridoException();
        }
        ConfigMerma configMerma = yaApartado
                ? limites.aplicable(empresaId, contenedor.getProductoId(), bodegaId)
                : limites.validar(empresaId, contenedor.getProductoId(), bodegaId, cantidadMerma, stockDisponible);
        if (motivoSolicitado == null) {
            motivoSolicitado = apartados.motivo(contenedor.getId()).orElse(null);
        }
        if (apartado.signum() > 0) {
            apartados.darDeBaja(contenedor.getId(), cantidadMerma);
        }

        return mermaMapper.toResponse(aplicar(contenedor, cantidadMerma, configMerma,
                tipo(configMerma, tipoMermaPorDefecto),
                motivoSolicitado != null ? motivoSolicitado : motivoPorDefecto,
                comentarios, descripcionOperacion));
    }

    private TipoMerma tipo(ConfigMerma configMerma, TipoMerma porDefecto) {
        return configMerma != null && configMerma.getTipoMerma() != null ? configMerma.getTipoMerma() : porDefecto;
    }

    private RegistroMerma aplicar(Contenedor contenedor, BigDecimal cantidadMerma, ConfigMerma configMerma,
                                  TipoMerma tipoMermaResuelto, MotivoMermaCodigo motivoResuelto,
                                  String comentarios, String descripcionOperacion) {
        Long empresaId = contenedor.getEmpresa().getId();
        Operacion operacion = operacionService.crearOperacion(
                contenedor,
                TipoOperacionCodigo.MERMA,
                cantidadMerma,
                construirDescripcionOperacion(descripcionOperacion, motivoResuelto, comentarios));

        RegistroMerma registro = RegistroMerma.builder()
                .empresa(contenedor.getEmpresa())
                .contenedor(contenedor)
                .cantidadMerma(cantidadMerma)
                .tipoMerma(tipoMermaResuelto)
                .motivoCodigo(motivoResuelto)
                .operacion(operacion)
                .configMerma(configMerma)
                .comentarios(comentarios)
                .build();

        registro = registroMermaRepository.save(registro);

        log.info("Merma registrada: contenedor={}, cantidad={}, empresa={}, tipo={}",
                contenedor.getCodigoBarras(), cantidadMerma, empresaId, tipoMermaResuelto);

        eventPublisher.publishEvent(new MermaRegistradaEvent(
                registro.getId(),
                empresaId,
                contenedor.getId(),
                contenedor.getProductoId(),
                contenedor.getBodega() != null ? contenedor.getBodega().getId() : null,
                cantidadMerma,
                tipoMermaResuelto.name()));

        return registro;
    }

    private String construirDescripcionOperacion(String descripcionBase,
                                                 MotivoMermaCodigo motivoCodigo,
                                                 String comentarios) {
        String descripcion = descripcionBase;
        if (motivoCodigo != null) {
            descripcion = descripcion + " (" + motivoCodigo.getNombre() + ")";
        }
        if (comentarios == null || comentarios.isBlank()) {
            return descripcion;
        }
        return descripcion + ": " + comentarios;
    }

    private static boolean deLoPedido(Contenedor c, CrearMermaPorProductoRequest request) {
        return (request.loteId() == null || c.getLote() != null && request.loteId().equals(c.getLote().getId()))
                && (request.numeroLote() == null || request.numeroLote().equalsIgnoreCase(c.getNumeroLote()))
                && (request.ubicacionId() == null || request.ubicacionId().equals(c.getUbicacion().getId()));
    }
}
