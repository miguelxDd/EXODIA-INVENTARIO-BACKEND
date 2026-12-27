package com.exodia.inventario.aplicacion.comando.impl;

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
import com.exodia.inventario.repository.extension.ConfigMermaRepository;
import com.exodia.inventario.repository.extension.ConfiguracionProductoRepository;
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

    private final RegistroMermaRepository registroMermaRepository;
    private final ConfigMermaRepository configMermaRepository;
    private final ConfiguracionProductoRepository configuracionProductoRepository;
    private final ContenedorRepository contenedorRepository;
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
                request.contenedorId(),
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
        return mermaSugerida.sugerir(buscarConfigMermaAplicable(empresaId, productoId, bodegaId), cantidad);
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
                .orElseThrow(() -> new OperacionInvalidaException("Politica de salida no admitida: " + politica));

        List<Long> ids = stockQueryService.obtenerContenedoresDisponiblesFEFO(
                        empresaId, request.productoId(), request.bodegaId(), request.unidadId()).stream()
                .map(ContenedorStockProjection::getContenedorId)
                .sorted()
                .toList();
        // Se bloquea por id antes de leer saldos para que dos salidas no se crucen.
        List<Contenedor> candidatos = ids.stream()
                .map(id -> (simular ? contenedorRepository.findById(id) : contenedorRepository.findByIdForUpdate(id))
                        .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id)))
                .sorted(orden.orden())
                .toList();

        var disponibles = new LinkedHashMap<Contenedor, BigDecimal>();
        for (Contenedor contenedor : candidatos) {
            BigDecimal disponible = stockQueryService.obtenerStockDisponible(contenedor.getId());
            if (disponible.signum() > 0) {
                disponibles.put(contenedor, disponible);
            }
        }
        BigDecimal total = disponibles.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(request.cantidad()) < 0) {
            throw new StockInsuficienteException(request.productoId(), request.cantidad(), total);
        }
        ConfigMerma configMerma = validarLimites(empresaId, request.productoId(), request.bodegaId(),
                request.cantidad(), total);
        MotivoMermaCodigo motivo = request.motivoCodigo() != null ? request.motivoCodigo() : MotivoMermaCodigo.OTRO;

        var asignaciones = new ArrayList<MermaPorProductoResponse.Asignacion>();
        BigDecimal restante = request.cantidad();
        for (var entrada : disponibles.entrySet()) {
            if (restante.signum() == 0) break;
            Contenedor contenedor = entrada.getKey();
            BigDecimal parte = restante.min(entrada.getValue());
            restante = restante.subtract(parte);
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
                "Merma automatica en recepcion");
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
        return registroMermaRepository.findByEmpresaId(empresaId, pageable)
                .map(mermaMapper::toResponse);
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

        ConfigMerma configMerma = validarLimites(empresaId, contenedor.getProductoId(),
                contenedor.getBodega() != null ? contenedor.getBodega().getId() : null,
                cantidadMerma, stockDisponible);

        return mermaMapper.toResponse(aplicar(contenedor, cantidadMerma, configMerma,
                tipo(configMerma, tipoMermaPorDefecto),
                motivoSolicitado != null ? motivoSolicitado : motivoPorDefecto,
                comentarios, descripcionOperacion));
    }

    private ConfigMerma validarLimites(Long empresaId, Long productoId, Long bodegaId,
                                       BigDecimal cantidadMerma, BigDecimal stockDisponible) {
        ConfigMerma configMerma = buscarConfigMermaAplicable(empresaId, productoId, bodegaId);
        if (configMerma != null) {
            validarMermaContraConfig(configMerma, cantidadMerma, stockDisponible, empresaId, productoId, bodegaId);
        } else {
            validarToleranciaProducto(empresaId, productoId, cantidadMerma, stockDisponible);
        }
        return configMerma;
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
            descripcion = descripcion + " [" + motivoCodigo.name() + "]";
        }
        if (comentarios == null || comentarios.isBlank()) {
            return descripcion;
        }
        return descripcion + ": " + comentarios;
    }

    private ConfigMerma buscarConfigMermaAplicable(Long empresaId, Long productoId, Long bodegaId) {
        // Buscar config especifica (empresa+producto+bodega)
        return configMermaRepository.findFirstByEmpresaIdAndActivoTrueAndProductoIdAndBodegaIdOrderByIdAsc(
                        empresaId, productoId, bodegaId)
                // Fallback: config por producto sin bodega
                .or(() -> configMermaRepository.findFirstByEmpresaIdAndActivoTrueAndProductoIdAndBodegaIdOrderByIdAsc(
                        empresaId, productoId, null))
                // Fallback: config global de empresa
                .or(() -> configMermaRepository.findFirstByEmpresaIdAndActivoTrueAndProductoIdAndBodegaIdOrderByIdAsc(
                        empresaId, null, null))
                .orElse(null);
    }

    private void validarMermaContraConfig(ConfigMerma config, BigDecimal cantidadMerma,
                                            BigDecimal stockDisponible,
                                            Long empresaId, Long productoId, Long bodegaId) {
        if (config.getPorcentajeMerma() != null && stockDisponible.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal limitePorc = stockDisponible.multiply(config.getPorcentajeMerma())
                    .divide(BigDecimal.valueOf(100), 6, java.math.RoundingMode.HALF_UP);
            if (cantidadMerma.compareTo(limitePorc) > 0) {
                throw new OperacionInvalidaException(String.format(
                        "Merma (%s) excede el porcentaje configurado (%s%% = %s) para config %d",
                        cantidadMerma, config.getPorcentajeMerma(), limitePorc, config.getId()));
            }
        }
        if (config.getCantidadFijaMerma() != null) {
            if (cantidadMerma.compareTo(config.getCantidadFijaMerma()) > 0) {
                throw new OperacionInvalidaException(String.format(
                        "Merma (%s) excede la cantidad fija configurada (%s) para config %d",
                        cantidadMerma, config.getCantidadFijaMerma(), config.getId()));
            }
        }
        // Validar frecuencia: si hay frecuenciaDias, no permitir merma si ya se registro una en ese periodo
        if (config.getFrecuenciaDias() != null && config.getFrecuenciaDias() > 0) {
            OffsetDateTime desde = OffsetDateTime.now().minusDays(config.getFrecuenciaDias());
            registroMermaRepository.findUltimaMermaDentroDeVentana(empresaId, productoId, bodegaId, desde)
                    .ifPresent(ultimaMerma -> {
                        throw new OperacionInvalidaException(String.format(
                                "Ya se registro merma para producto %d dentro de los ultimos %d dias (ultima: %s)",
                                productoId, config.getFrecuenciaDias(), ultimaMerma.getCreadoEn()));
                    });
        }
    }

    private void validarToleranciaProducto(Long empresaId, Long productoId,
                                            BigDecimal cantidadMerma, BigDecimal stockDisponible) {
        configuracionProductoRepository.findByEmpresaIdAndProductoId(empresaId, productoId)
                .ifPresent(configProd -> {
                    if (configProd.getToleranciaMerma() != null
                            && configProd.getToleranciaMerma().compareTo(BigDecimal.ZERO) > 0
                            && stockDisponible.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal limite = stockDisponible.multiply(configProd.getToleranciaMerma())
                                .divide(BigDecimal.valueOf(100), 6, java.math.RoundingMode.HALF_UP);
                        if (cantidadMerma.compareTo(limite) > 0) {
                            throw new OperacionInvalidaException(String.format(
                                    "Merma (%s) excede la tolerancia del producto (%s%% = %s)",
                                    cantidadMerma, configProd.getToleranciaMerma(), limite));
                        }
                    }
                });
    }
}
