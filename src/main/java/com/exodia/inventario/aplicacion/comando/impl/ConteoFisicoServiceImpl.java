package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.sesion.SegundaFirma;
import com.exodia.inventario.repository.FiltrosDocumento;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto;
import com.exodia.inventario.aplicacion.consulta.alcance.Alcance;
import com.exodia.inventario.aplicacion.consulta.alcance.SelectorAlcance;
import com.exodia.inventario.interfaz.dto.request.CrearConteoAlcanceRequest;
import com.exodia.inventario.repository.existencias.ExistenciasRepository;
import com.exodia.inventario.repository.projection.ContenedorExistencia;
import org.springframework.data.domain.AuditorAware;
import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.aplicacion.comando.ConteoFisicoService;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.evento.ConteoAplicadoEvent;
import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.TipoAjuste;
import com.exodia.inventario.domain.modelo.conteo.ConteoFisico;
import com.exodia.inventario.domain.modelo.conteo.ConteoLinea;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.exception.AjusteNoAplicableException;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CrearConteoFisicoRequest;
import com.exodia.inventario.interfaz.dto.request.RegistrarConteoLineaRequest;
import com.exodia.inventario.interfaz.dto.response.ConteoFisicoResponse;
import com.exodia.inventario.interfaz.mapper.ConteoFisicoMapper;
import com.exodia.inventario.repository.ajuste.AjusteRepository;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.TipoAjusteRepository;
import com.exodia.inventario.repository.conteo.ConteoFisicoRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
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
public class ConteoFisicoServiceImpl implements ConteoFisicoService {

    private static final FiltrosDocumento.Campos CAMPOS = new FiltrosDocumento.Campos(
            "numeroConteo", "fechaConteo", r -> r.get("estado"), List.of("bodega"));

    private static final int MAX_CONTENEDORES = 2000;

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final BloqueoProducto bloqueoProducto;
    private final ConteoFisicoRepository conteoFisicoRepository;
    private final EmpresaRepository empresaRepository;
    private final BodegaRepository bodegaRepository;
    private final ContenedorRepository contenedorRepository;
    private final AjusteRepository ajusteRepository;
    private final TipoAjusteRepository tipoAjusteRepository;
    private final OperacionService operacionService;
    private final StockQueryService stockQueryService;
    private final BarcodeService barcodeService;
    private final ConteoFisicoMapper conteoFisicoMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final SelectorAlcance selectorAlcance;
    private final ExistenciasRepository existencias;
    private final AuditorAware<Long> auditor;
    private final com.exodia.inventario.aplicacion.comando.costeo.CosteoService costeo;

    @Override
    @Transactional
    public ConteoFisicoResponse crear(Long empresaId, CrearConteoFisicoRequest request) {
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Bodega bodega = bodegaRepository.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));

        String numeroConteo = barcodeService.generarBarcode(empresaId, "CNT");

        ConteoFisico conteo = ConteoFisico.builder()
                .empresa(empresa)
                .numeroConteo(numeroConteo)
                .bodega(bodega)
                .comentarios(request.comentarios())
                .build();

        conteo = conteoFisicoRepository.save(conteo);

        log.info("Conteo fisico {} creado en bodega {} para empresa {}",
                numeroConteo, bodega.getCodigo(), empresaId);

        return responder(conteo);
    }

    @Override
    @Transactional
    public ConteoFisicoResponse crearPorAlcance(Long empresaId, CrearConteoAlcanceRequest request) {
        Alcance alcance = selectorAlcance.resolver(empresaId, request.codigo(), request.tipo(), request.id());
        List<ContenedorExistencia> contenidos = existencias.contenedores(
                empresaId, alcance.filtro(), false, MAX_CONTENEDORES + 1, 0);
        if (contenidos.isEmpty()) {
            throw new OperacionInvalidaException("El alcance no tiene existencias que contar");
        }
        if (contenidos.size() > MAX_CONTENEDORES) {
            throw new OperacionInvalidaException("El alcance supera " + MAX_CONTENEDORES
                    + " contenedores; cuenta un nivel más abajo");
        }
        long bodegaId = contenidos.getFirst().bodegaId();
        bloqueoProducto.exigirLibre(empresaId, contenidos.stream().map(ContenedorExistencia::productoId).toList());
        if (contenidos.stream().anyMatch(c -> c.bodegaId() != bodegaId)) {
            throw new OperacionInvalidaException("El alcance abarca varias bodegas; cuenta una a la vez");
        }
        ConteoFisico conteo = ConteoFisico.builder()
                .empresa(empresaRepository.findById(empresaId)
                        .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId)))
                .numeroConteo(barcodeService.generarBarcode(empresaId, "CNT"))
                .bodega(bodegaRepository.findById(bodegaId)
                        .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId)))
                .comentarios(request.comentarios())
                .ciego(request.ciego() == null || request.ciego())
                .alcanceTipo(alcance.tipo().name())
                .alcanceId(alcance.id())
                .build();
        for (ContenedorExistencia c : contenidos) {
            conteo.getLineas().add(ConteoLinea.builder()
                    .conteoFisico(conteo)
                    .contenedor(contenedorRepository.getReferenceById(c.contenedorId()))
                    .cantidadSistema(c.saldo())
                    .build());
        }
        return responder(conteoFisicoRepository.save(conteo));
    }

    private ConteoFisicoResponse responder(ConteoFisico conteo) {
        ConteoFisicoResponse respuesta = conteoFisicoMapper.toResponse(conteo);
        return Boolean.TRUE.equals(conteo.getCiego()) && "EN_PROGRESO".equals(conteo.getEstado())
                ? respuesta.sinEsperado() : respuesta;
    }

    @Override
    @Transactional
    public ConteoFisicoResponse registrarLinea(Long empresaId, Long conteoId,
                                                RegistrarConteoLineaRequest request) {
        ConteoFisico conteo = conteoFisicoRepository.findById(conteoId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("ConteoFisico", conteoId));

        if (!"EN_PROGRESO".equals(conteo.getEstado())) {
            throw new OperacionInvalidaException(
                    "Solo se pueden registrar líneas en conteos EN_PROGRESO, actual: " + conteo.getEstado());
        }

        Long bodegaIdConteo = conteo.getBodega().getId();

        Contenedor contenedor = contenedorRepository.findById(request.contenedorId())
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .filter(c -> c.getBodega().getId().equals(bodegaIdConteo))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", request.contenedorId()));

        bloqueoProducto.exigirLibre(empresaId, List.of(contenedor.getProductoId()));
        BigDecimal cantidadSistema = stockQueryService.obtenerStockContenedor(contenedor.getId());

        ConteoLinea existente = conteo.getLineas().stream()
                .filter(l -> l.getContenedor().getId().equals(request.contenedorId()))
                .findFirst().orElse(null);
        if (existente != null && existente.getCantidadContada() != null) {
            throw new OperacionInvalidaException(
                    "El contenedor " + contenedor.getCodigoBarras() + " ya se contó");
        }

        BigDecimal diferencia = request.cantidadContada().subtract(cantidadSistema);

        ConteoLinea linea = existente;
        if (linea == null) {
            linea = ConteoLinea.builder()
                    .conteoFisico(conteo)
                    .contenedor(contenedor)
                    .build();
            conteo.getLineas().add(linea);
        }
        linea.setUnidad(contenedor.getUnidad());
        linea.setCantidadSistema(cantidadSistema);
        linea.setCantidadContada(request.cantidadContada());
        linea.setDiferencia(diferencia);
        linea.setContadoPor(auditor.getCurrentAuditor().orElse(null));
        conteo = conteoFisicoRepository.save(conteo);

        log.info("Linea registrada en conteo {}: contenedor={}, sistema={}, contada={}, diferencia={}",
                conteo.getNumeroConteo(), contenedor.getCodigoBarras(),
                cantidadSistema, request.cantidadContada(), diferencia);

        return responder(conteo);
    }

    @Override
    @Transactional
    public ConteoFisicoResponse aplicar(Long empresaId, Long conteoId) {
        ConteoFisico conteo = conteoFisicoRepository.findById(conteoId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("ConteoFisico", conteoId));

        if (!"EN_PROGRESO".equals(conteo.getEstado())) {
            throw new OperacionInvalidaException(
                    "Solo se pueden aplicar conteos EN_PROGRESO, actual: " + conteo.getEstado());
        }

        if (conteo.getLineas().isEmpty()) {
            throw new OperacionInvalidaException("El conteo no tiene líneas registradas");
        }

        if (conteo.getLineas().stream().anyMatch(l -> l.getCantidadContada() == null)) {
            throw new OperacionInvalidaException("Faltan contenedores por contar");
        }
        if (conteo.getAlcanceTipo() != null) {
            Long aprobador = auditor.getCurrentAuditor().orElse(null);
            if (conteo.getLineas().stream().anyMatch(l -> java.util.Objects.equals(l.getContadoPor(), aprobador))) {
                if (!SegundaFirma.exento()) {
                    throw new com.exodia.inventario.exception.AprobacionPropiaException();
                }
                conteo.setNotaAprobacion(SegundaFirma.CONSTANCIA);
            }
        }

        exigirEnLaBodega(empresaId, conteo);

        String numeroAjuste = barcodeService.generarBarcode(empresaId, "AJC");

        TipoAjuste tipoAjusteDiferenciaConteo = tipoAjusteRepository
                .findByCodigo("DIFERENCIA_CONTEO")
                .orElseThrow(() -> new OperacionInvalidaException(
                        "TipoAjuste DIFERENCIA_CONTEO no encontrado en catálogo"));

        Ajuste ajuste = Ajuste.builder()
                .empresa(conteo.getEmpresa())
                .numeroAjuste(numeroAjuste)
                .bodega(conteo.getBodega())
                .tipoAjuste(tipoAjusteDiferenciaConteo)
                .motivo("Ajuste por conteo físico " + conteo.getNumeroConteo())
                .tipoReferencia(TipoReferencia.CONTEO_FISICO)
                .build();
        ajuste.setNotaAprobacion(conteo.getNotaAprobacion());

        ajuste = ajusteRepository.save(ajuste);

        List<Long> ajusteIds = new ArrayList<>();
        int ajustesPositivos = 0;
        int ajustesNegativos = 0;

        List<ConteoLinea> lineasConDiferencia = conteo.getLineas().stream()
                .filter(l -> l.getDiferencia().compareTo(BigDecimal.ZERO) != 0)
                .sorted((a, b) -> a.getContenedor().getId().compareTo(b.getContenedor().getId()))
                .toList();

        costeo.bloquear(empresaId, lineasConDiferencia.stream()
                .map(l -> l.getContenedor().getProductoId()).toList());

        for (ConteoLinea linea : lineasConDiferencia) {
            Contenedor contenedor = contenedorRepository.findByIdForUpdate(empresaId, linea.getContenedor().getId())
                    .orElseThrow(() -> new EntidadNoEncontradaException(
                            "Contenedor", linea.getContenedor().getId()));

            if (linea.contadaEnOtraUnidad()) {
                throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras()
                        + " cambió de unidad después de contarlo: cancela el conteo y vuelve a contar");
            }

            BigDecimal stockActual = stockQueryService.obtenerStockContenedor(contenedor.getId());
            BigDecimal cantidadAjuste = linea.getCantidadContada().subtract(stockActual);

            if (cantidadAjuste.compareTo(BigDecimal.ZERO) == 0) {
                linea.setAplicado(true);
                continue;
            }

            TipoOperacionCodigo tipoCodigo = cantidadAjuste.compareTo(BigDecimal.ZERO) > 0
                    ? TipoOperacionCodigo.CONTEO_POSITIVO
                    : TipoOperacionCodigo.CONTEO_NEGATIVO;

            Operacion operacion = operacionService.crearOperacion(
                    contenedor,
                    tipoCodigo,
                    cantidadAjuste.abs(),
                    "Conteo físico " + conteo.getNumeroConteo(),
                    TipoReferencia.CONTEO_FISICO,
                    conteo.getId(),
                    linea.getId());

            AjusteLinea ajusteLinea = AjusteLinea.builder()
                    .ajuste(ajuste)
                    .contenedor(contenedor)
                    .cantidadAnterior(stockActual)
                    .cantidadNueva(linea.getCantidadContada())
                    .cantidadAjuste(cantidadAjuste)
                    .operacion(operacion)
                    .build();

            ajuste.getLineas().add(ajusteLinea);
            linea.setAplicado(true);

            ajusteIds.add(ajuste.getId());
            if (cantidadAjuste.compareTo(BigDecimal.ZERO) > 0) {
                ajustesPositivos++;
            } else {
                ajustesNegativos++;
            }
        }

        ajuste = ajusteRepository.save(ajuste);
        conteo.setAjusteGenerado(ajuste);
        conteo.setEstado("APLICADO");
        conteo = conteoFisicoRepository.save(conteo);

        log.info("Conteo fisico {} aplicado: {} ajustes positivos, {} ajustes negativos",
                conteo.getNumeroConteo(), ajustesPositivos, ajustesNegativos);

        eventPublisher.publishEvent(new ConteoAplicadoEvent(
                conteo.getId(), empresaId, conteo.getBodega().getId(),
                ajusteIds, ajustesPositivos, ajustesNegativos));

        return responder(conteo);
    }

    private void exigirEnLaBodega(Long empresaId, ConteoFisico conteo) {
        List<String> trasladados = conteo.getLineas().stream()
                .map(l -> l.getContenedor().getId())
                .sorted()
                .map(id -> contenedorRepository.findByIdForUpdate(empresaId, id)
                        .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id)))
                .filter(c -> !c.getBodega().getId().equals(conteo.getBodega().getId()))
                .map(Contenedor::getCodigoBarras)
                .toList();
        if (!trasladados.isEmpty()) {
            throw new AjusteNoAplicableException("Se trasladaron a otra bodega después de contarlos: "
                    + String.join(", ", trasladados)
                    + ". Devuélvelos a la bodega del conteo o cancélalo y vuelve a contar");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ConteoFisicoResponse obtenerPorId(Long empresaId, Long conteoId) {
        ConteoFisico conteo = conteoFisicoRepository.findById(conteoId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("ConteoFisico", conteoId));
        return responder(conteo);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ConteoFisicoResponse> listarPorEmpresa(Long empresaId, FiltroDocumentoRequest filtro, Pageable pageable) {
        return conteoFisicoRepository.findAll(FiltrosDocumento.de(empresaId, filtro, CAMPOS, alcanceBodegas.visibles(empresaId)), FiltrosDocumento.recientes(pageable))
                .map(this::responder);
    }

    @Override
    @Transactional
    public ConteoFisicoResponse cancelar(Long empresaId, Long conteoId) {
        ConteoFisico conteo = conteoFisicoRepository.findById(conteoId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("ConteoFisico", conteoId));

        if (!"EN_PROGRESO".equals(conteo.getEstado())) {
            throw new OperacionInvalidaException(
                    "Solo se pueden cancelar conteos EN_PROGRESO, actual: " + conteo.getEstado());
        }

        conteo.setEstado("CANCELADO");
        conteo = conteoFisicoRepository.save(conteo);

        log.info("Conteo fisico {} cancelado", conteo.getNumeroConteo());

        return responder(conteo);
    }
}
