package com.exodia.inventario.aplicacion.comando.impl;

import java.util.ArrayList;
import java.util.List;
import com.exodia.inventario.repository.FiltrosDocumento;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto;
import com.exodia.inventario.aplicacion.comando.AjusteInventarioService;
import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.aplicacion.comando.ajuste.AplicadorAjuste;
import com.exodia.inventario.aplicacion.comando.ajuste.EvaluadorAprobacionAjuste;
import com.exodia.inventario.domain.enums.EstadoAjuste;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.infraestructura.integracion.EventosNotificaciones;
import org.springframework.data.domain.AuditorAware;
import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.TipoAjuste;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.ContenedorFueraDeBodegaException;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.AjusteLineaRequest;
import com.exodia.inventario.interfaz.dto.request.CrearAjusteRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;
import com.exodia.inventario.interfaz.mapper.AjusteMapper;
import com.exodia.inventario.repository.ajuste.AjusteRepository;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.TipoAjusteRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.aplicacion.comando.MotivoAjusteService;
import com.exodia.inventario.domain.modelo.ajuste.MotivoAjuste;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class AjusteInventarioServiceImpl implements AjusteInventarioService {

    private static final FiltrosDocumento.Campos CAMPOS = new FiltrosDocumento.Campos(
            "numeroAjuste", "creadoEn", r -> r.get("estado"), List.of("bodega"));

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final BloqueoProducto bloqueoProducto;
    private final AjusteRepository ajusteRepository;
    private final EmpresaRepository empresaRepository;
    private final BodegaRepository bodegaRepository;
    private final TipoAjusteRepository tipoAjusteRepository;
    private final ContenedorRepository contenedorRepository;
    private final StockQueryService stockQueryService;
    private final BarcodeService barcodeService;
    private final AjusteMapper ajusteMapper;
    private final AplicadorAjuste aplicador;
    private final EvaluadorAprobacionAjuste evaluador;
    private final EventosNotificaciones eventos;
    private final AuditorAware<Long> auditor;
    private final com.exodia.inventario.aplicacion.comando.costeo.CosteoService costeo;
    private final com.exodia.inventario.aplicacion.comando.RespaldoService respaldos;
    private final MotivoAjusteService motivos;

    @Override
    @Transactional
    public AjusteResponse crear(Long empresaId, CrearAjusteRequest request) {
        bloqueoProducto.exigirLibre(empresaId, contenedorRepository.productosDe(empresaId,
                request.lineas().stream().map(AjusteLineaRequest::contenedorId).toList()));
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Bodega bodega = bodegaRepository.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));

        TipoAjuste tipoAjuste = tipoAjusteRepository.findByCodigo(request.tipoAjusteCodigo())
                .orElseThrow(() -> new OperacionInvalidaException(
                        "Tipo de ajuste no encontrado: " + request.tipoAjusteCodigo()));

        MotivoAjuste motivoAjuste = motivos.exigir(empresaId, request.motivoAjusteId());
        String numeroAjuste = barcodeService.generarBarcode(empresaId, "AJU");

        Ajuste ajuste = Ajuste.builder()
                .empresa(empresa)
                .numeroAjuste(numeroAjuste)
                .bodega(bodega)
                .tipoAjuste(tipoAjuste)
                .motivo(request.motivo() == null && motivoAjuste != null ? motivoAjuste.getNombre() : request.motivo())
                .motivoAjuste(motivoAjuste)
                .tipoReferencia(TipoReferencia.AJUSTE)
                .build();

        ajuste = ajusteRepository.save(ajuste);

        request.lineas().stream().map(AjusteLineaRequest::contenedorId).distinct().sorted()
                .forEach(id -> contenedorRepository.findByIdForUpdate(empresaId, id));

        costeo.bloquear(empresaId, request.lineas().stream()
                .map(l -> contenedorRepository.findById(l.contenedorId()).orElse(null))
                .filter(c -> c != null && c.getEmpresa().getId().equals(empresaId))
                .map(Contenedor::getProductoId).toList());

        List<AjusteLinea> lineas = new ArrayList<>();
        for (AjusteLineaRequest lineaReq : request.lineas()) {
            lineas.add(medir(ajuste, empresa, lineaReq));
        }
        var medida = evaluador.evaluar(empresaId, lineas);
        ajuste.setSolicitadoPor(auditor.getCurrentAuditor().orElse(null));
        if (medida.requiereAprobacion()) {
            exigirContenedoresDistintos(lineas);
            ajuste.setEstado(EstadoAjuste.PENDIENTE);
        }
        for (AjusteLinea linea : lineas) {
            if (ajuste.getEstado() == EstadoAjuste.APLICADO) {
                aplicador.aplicar(ajuste, linea);
            }
            ajuste.getLineas().add(linea);
        }

        ajuste = ajusteRepository.saveAndFlush(ajuste);
        respaldos.registrar(empresaId, com.exodia.inventario.domain.enums.ReferenciaRespaldo.AJUSTE,
                ajuste.getId(), request.documento(), request.terceroId());
        if (ajuste.getEstado() == EstadoAjuste.PENDIENTE) {
            eventos.ajustePendiente(ajuste, medida.unidades());
        }

        log.info("Ajuste {} {} con {} lineas en bodega {} para empresa {}",
                numeroAjuste, ajuste.getEstado(), request.lineas().size(), bodega.getCodigo(), empresaId);

        return ajusteMapper.toResponse(ajuste);
    }

    @Override
    @Transactional(readOnly = true)
    public AjusteResponse obtenerPorId(Long empresaId, Long ajusteId) {
        Ajuste ajuste = ajusteRepository.findById(ajusteId)
                .filter(a -> a.getEmpresa().getId().equals(empresaId))
                .filter(a -> Boolean.TRUE.equals(a.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ajuste", ajusteId));
        return ajusteMapper.toResponse(ajuste);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AjusteResponse> listarPorEmpresa(Long empresaId, FiltroDocumentoRequest filtro, Pageable pageable) {
        return ajusteRepository.findAll(FiltrosDocumento.de(empresaId, filtro, CAMPOS, alcanceBodegas.visibles(empresaId)), FiltrosDocumento.recientes(pageable))
                .map(ajusteMapper::toResponse);
    }

    /** Valida la línea contra el saldo actual sin tocar el kardex. */
    private AjusteLinea medir(Ajuste ajuste, Empresa empresa, AjusteLineaRequest lineaReq) {
        BigDecimal stockActual = stockQueryService.obtenerStockContenedor(lineaReq.contenedorId());
        boolean esDeduccion = lineaReq.cantidadNueva() != null
                && lineaReq.cantidadNueva().compareTo(stockActual) < 0;

        Contenedor contenedor = (esDeduccion
                ? contenedorRepository.findByIdForUpdate(empresa.getId(), lineaReq.contenedorId())
                : contenedorRepository.findById(lineaReq.contenedorId())
                        .filter(c -> c.getEmpresa().getId().equals(empresa.getId())))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", lineaReq.contenedorId()));
        if (!contenedor.getBodega().getId().equals(ajuste.getBodega().getId())) {
            throw new ContenedorFueraDeBodegaException(contenedor.getCodigoBarras(), ajuste.getBodega().getCodigo());
        }

        if (esDeduccion) {
            stockActual = stockQueryService.obtenerStockContenedor(lineaReq.contenedorId());
            BigDecimal cantidadDeducir = stockActual.subtract(lineaReq.cantidadNueva());
            var resultado = aplicador.evaluarDeduccion(contenedor, cantidadDeducir);
            if (!resultado.valido()) {
                throw new StockInsuficienteException(lineaReq.contenedorId(), cantidadDeducir,
                        stockQueryService.obtenerStockDisponible(lineaReq.contenedorId()));
            }
        }

        return AjusteLinea.builder()
                .ajuste(ajuste)
                .contenedor(contenedor)
                .cantidadAnterior(stockActual)
                .cantidadNueva(lineaReq.cantidadNueva())
                .cantidadAjuste(lineaReq.cantidadNueva() == null ? BigDecimal.ZERO
                        : lineaReq.cantidadNueva().subtract(stockActual))
                .precioAnterior(contenedor.getPrecioUnitario())
                .precioNuevo(lineaReq.precioNuevo())
                .build();
    }

    private void exigirContenedoresDistintos(List<AjusteLinea> lineas) {
        if (lineas.stream().map(l -> l.getContenedor().getId()).distinct().count() < lineas.size()) {
            throw new OperacionInvalidaException(
                    "Un ajuste que requiere aprobación lleva una sola línea por contenedor");
        }
    }
}
