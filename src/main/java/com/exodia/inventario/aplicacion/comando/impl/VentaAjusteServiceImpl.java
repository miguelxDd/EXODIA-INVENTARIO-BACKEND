package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto;
import com.exodia.inventario.aplicacion.consulta.Rotulos;

import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.VentaAjusteService;
import com.exodia.inventario.aplicacion.comando.salida.SelectorStockVenta;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.evento.VentaFacturadaAjustadaEvent;
import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.TipoAjuste;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.domain.servicio.PoliticaFEFO;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.infraestructura.integracion.VentasAdapter;
import com.exodia.inventario.interfaz.dto.request.AjusteVentaLineaRequest;
import com.exodia.inventario.interfaz.dto.request.CrearAjusteVentaRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;
import com.exodia.inventario.interfaz.mapper.AjusteMapper;
import com.exodia.inventario.repository.ajuste.AjusteRepository;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.TipoAjusteRepository;
import com.exodia.inventario.aplicacion.comando.unidad.LocalizadorUnidad;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class VentaAjusteServiceImpl implements VentaAjusteService {

    private static final String TIPO_AJUSTE_VENTA_FACTURADA = "VENTA_FACTURADA";

    private final BloqueoProducto bloqueoProducto;
    private final ProductoAdapter productoAdapter;
    private final AjusteRepository ajusteRepository;
    private final EmpresaRepository empresaRepository;
    private final BodegaRepository bodegaRepository;
    private final TipoAjusteRepository tipoAjusteRepository;
    private final LocalizadorUnidad unidades;
    private final ContenedorRepository contenedorRepository;
    private final OperacionService operacionService;
    private final StockQueryService stockQueryService;
    private final BarcodeService barcodeService;
    private final ConfiguracionEmpresaService configuracionEmpresaService;
    private final PoliticaFEFO politicaFEFO;
    private final PoliticaDeduccionStock politicaDeduccionStock;
    private final VentasAdapter ventasAdapter;
    private final AjusteMapper ajusteMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final SelectorStockVenta selector;
    private final com.exodia.inventario.aplicacion.comando.costeo.CosteoService costeo;
    private final com.exodia.inventario.aplicacion.comando.RespaldoService respaldos;
    private final Rotulos rotulos;

    @Override
    @Transactional
    public AjusteResponse crear(Long empresaId, CrearAjusteVentaRequest request) {
        bloqueoProducto.exigirLibre(empresaId,
                request.lineas().stream().map(AjusteVentaLineaRequest::productoId).toList());
        productoAdapter.verificar(empresaId, request.lineas().stream()
                .map(l -> ProductoAdapter.Referencia.deSalida(l.productoId(), l.unidadId()))
                .toList(), java.util.Set.of());
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Bodega bodega = bodegaRepository.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));

        TipoAjuste tipoAjuste = tipoAjusteRepository.findByCodigo(TIPO_AJUSTE_VENTA_FACTURADA)
                .orElseThrow(() -> new OperacionInvalidaException(
                        "Tipo de ajuste no encontrado: " + TIPO_AJUSTE_VENTA_FACTURADA));

        ventasAdapter.validarVentaFacturada(
                empresaId,
                request.ventaId(),
                request.bodegaId(),
                request.lineas().stream()
                        .map(linea -> new VentasAdapter.LineaVentaSolicitud(
                                linea.productoId(),
                                linea.unidadId(),
                                linea.cantidad()))
                        .toList());

        ConfiguracionEmpresa configuracionEmpresa = configuracionEmpresaService.obtenerEntidadOCrear(empresaId);
        String politicaSalida = resolverPoliticaSalida(configuracionEmpresa);
        String numeroAjuste = barcodeService.generarBarcode(empresaId, "VTA");

        Ajuste ajuste = Ajuste.builder()
                .empresa(empresa)
                .numeroAjuste(numeroAjuste)
                .bodega(bodega)
                .tipoAjuste(tipoAjuste)
                .motivo(construirMotivo(request))
                .tipoReferencia(TipoReferencia.VENTA)
                .referenciaId(request.ventaId())
                .build();

        ajuste = ajusteRepository.save(ajuste);

        List<Long> contenedorIdsAfectados = new ArrayList<>();
        List<Long> productoIdsAfectados = new ArrayList<>();

        SelectorStockVenta.Seleccion seleccion = selector.preparar(
                empresaId, bodega.getId(), request.ventaId(), politicaSalida, request.lineas());

        costeo.bloquear(empresaId, request.lineas().stream().map(AjusteVentaLineaRequest::productoId).toList());

        for (AjusteVentaLineaRequest lineaReq : seleccion.lineasEnOrdenDeAsignacion()) {
            Unidad unidad = unidades.buscar(empresaId, lineaReq.unidadId())
                    .filter(u -> u.getEmpresa().getId().equals(empresaId))
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", lineaReq.unidadId()));

            procesarAsignaciones(
                    ajuste,
                    empresa,
                    bodega.getId(),
                    request.ventaId(),
                    lineaReq,
                    unidad,
                    seleccion,
                    seleccion.asignar(lineaReq),
                    contenedorIdsAfectados,
                    productoIdsAfectados);
        }

        seleccion.cerrarReservasDeLaVenta();
        respaldos.registrar(empresaId, com.exodia.inventario.domain.enums.ReferenciaRespaldo.VENTA,
                request.ventaId(), request.documento(), request.terceroId());

        ajuste = ajusteRepository.save(ajuste);

        List<Long> contenedoresUnicos = contenedorIdsAfectados.stream().distinct().toList();

        log.info("Ajuste por venta {} creado con {} lineas reales y {} contenedores en bodega {}",
                numeroAjuste, ajuste.getLineas().size(), contenedoresUnicos.size(), bodega.getCodigo());

        eventPublisher.publishEvent(new VentaFacturadaAjustadaEvent(
                ajuste.getId(),
                empresaId,
                bodega.getId(),
                request.ventaId(),
                ajuste.getLineas().size(),
                productoIdsAfectados.stream().distinct().toList(),
                contenedoresUnicos));

        return ajusteMapper.toResponse(ajuste)
                .conAsignaciones(ajuste.getLineas().stream().map(ajusteMapper::toAsignacion).toList());
    }

    private void procesarAsignaciones(Ajuste ajuste,
                                      Empresa empresa,
                                      Long bodegaId,
                                      Long ventaId,
                                      AjusteVentaLineaRequest lineaReq,
                                      Unidad unidad,
                                      SelectorStockVenta.Seleccion seleccion,
                                      List<PoliticaFEFO.AsignacionContenedor> asignaciones,
                                      List<Long> contenedorIdsAfectados,
                                      List<Long> productoIdsAfectados) {
        for (PoliticaFEFO.AsignacionContenedor asignacion : asignaciones) {
            Contenedor contenedor = seleccion.contenedor(asignacion.contenedorId());

            validarContenedor(contenedor, empresa.getId(), bodegaId, lineaReq, unidad);

            BigDecimal stockActual = stockQueryService.obtenerStockContenedor(contenedor.getId());
            BigDecimal stockDisponible = seleccion.disponible(contenedor.getId());

            PoliticaDeduccionStock.ResultadoValidacion resultado = politicaDeduccionStock.evaluar(
                    contenedor.getEstado().getCodigo(), stockDisponible, asignacion.cantidad());

            if (!resultado.valido()) {
                throw new StockInsuficienteException(
                        contenedor.getId(), asignacion.cantidad(), stockDisponible);
            }

            Operacion operacion = operacionService.crearOperacion(
                    contenedor,
                    TipoOperacionCodigo.AJUSTE_VENTA,
                    asignacion.cantidad(),
                    String.format("Venta facturada %d: %s",
                            ventaId, ajuste.getNumeroAjuste()),
                    TipoReferencia.VENTA,
                    ventaId,
                    lineaReq.referenciaLineaId());

            seleccion.consumir(contenedor.getId(), asignacion.cantidad());

            BigDecimal cantidadNueva = stockActual.subtract(asignacion.cantidad());

            AjusteLinea linea = AjusteLinea.builder()
                    .ajuste(ajuste)
                    .contenedor(contenedor)
                    .cantidadAnterior(stockActual)
                    .cantidadNueva(cantidadNueva.max(BigDecimal.ZERO))
                    .cantidadAjuste(asignacion.cantidad().negate())
                    .precioAnterior(contenedor.getPrecioUnitario())
                    .precioNuevo(null)
                    .operacion(operacion)
                    .build();

            ajuste.getLineas().add(linea);
            contenedorIdsAfectados.add(contenedor.getId());
            productoIdsAfectados.add(contenedor.getProductoId());
        }
    }

    private void validarContenedor(Contenedor contenedor,
                                   Long empresaId,
                                   Long bodegaId,
                                   AjusteVentaLineaRequest lineaReq,
                                   Unidad unidad) {
        if (!contenedor.getEmpresa().getId().equals(empresaId)) {
            throw new OperacionInvalidaException(String.format(
                    "Contenedor %d no pertenece a la empresa %d",
                    contenedor.getId(), empresaId));
        }
        if (!contenedor.getBodega().getId().equals(bodegaId)) {
            throw new OperacionInvalidaException(String.format(
                    "Contenedor %d esta en bodega %d, no en la bodega %d",
                    contenedor.getId(), contenedor.getBodega().getId(), bodegaId));
        }
        if (!contenedor.getProductoId().equals(lineaReq.productoId())) {
            throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras() + " es del "
                    + rotulos.producto(empresaId, contenedor.getProductoId()) + " y la linea pide "
                    + rotulos.producto(empresaId, lineaReq.productoId()));
        }
        if (!contenedor.getUnidad().getId().equals(unidad.getId())) {
            throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras() + " del "
                    + rotulos.producto(empresaId, contenedor.getProductoId()) + " esta en "
                    + contenedor.getUnidad().getNombre() + " y la linea pide " + unidad.getNombre());
        }
    }

    private String resolverPoliticaSalida(ConfiguracionEmpresa configuracionEmpresa) {
        if (configuracionEmpresa == null || configuracionEmpresa.getPoliticaSalida() == null
                || configuracionEmpresa.getPoliticaSalida().isBlank()) {
            return "FEFO";
        }
        return configuracionEmpresa.getPoliticaSalida();
    }

    private String construirMotivo(CrearAjusteVentaRequest request) {
        String motivoBase = "Ajuste por venta facturada " + request.ventaId();
        if (request.comentarios() == null || request.comentarios().isBlank()) {
            return motivoBase;
        }
        return motivoBase + ": " + request.comentarios();
    }
}
