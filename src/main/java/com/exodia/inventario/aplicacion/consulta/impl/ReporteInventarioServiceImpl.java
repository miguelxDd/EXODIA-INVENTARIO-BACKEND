package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.consulta.DocumentosDeReferencia;
import com.exodia.inventario.aplicacion.consulta.ValorizacionAuxiliar;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.repository.costeo.LibroCostoRepository;
import com.exodia.inventario.repository.projection.ExistenciaCorte;
import com.exodia.inventario.repository.projection.TramoConsulta;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.aplicacion.consulta.ReporteInventarioService;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.response.AuxiliarInventarioMovimientoResponse;
import com.exodia.inventario.interfaz.dto.response.AuxiliarInventarioResponse;
import com.exodia.inventario.interfaz.dto.response.ValorizacionActualResponse;
import com.exodia.inventario.repository.contenedor.OperacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import com.exodia.inventario.aplicacion.consulta.RutasLegibles;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReporteInventarioServiceImpl implements ReporteInventarioService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final OperacionRepository operacionRepository;
    private final com.exodia.inventario.repository.costeo.ExistenciasFechaRepository existencias;
    private final com.exodia.inventario.aplicacion.comando.costeo.RelojInventario reloj;
    private final LibroCostoRepository libro;
    private final DocumentosDeReferencia documentos;
    private final RutasLegibles rutas;

    @Override
    public AuxiliarInventarioResponse generarAuxiliarInventario(Long empresaId,
                                                                Long productoId,
                                                                Long bodegaId,
                                                                Long sucursalId,
                                                                OffsetDateTime fechaDesde,
                                                                OffsetDateTime fechaHasta) {
        validarRangoFechas(fechaDesde, fechaHasta);

        var bodegas = alcanceBodegas.pedida(empresaId, bodegaId, sucursalId);
        boolean todas = bodegas.isEmpty();
        var enBodegas = todas ? java.util.Set.of(-1L) : bodegas;
        BigDecimal saldoInicialCantidad = fechaDesde != null
                ? operacionRepository.obtenerAcumuladoCantidadAntesDe(
                        empresaId, productoId, todas, enBodegas, fechaDesde)
                : BigDecimal.ZERO;

        BigDecimal saldoInicialValor = fechaDesde != null
                ? operacionRepository.obtenerAcumuladoValorAntesDe(
                        empresaId, productoId, todas, enBodegas, fechaDesde)
                : BigDecimal.ZERO;

        List<Operacion> operaciones = operacionRepository.findAuxiliarInventario(
                empresaId, productoId, todas, enBodegas, fechaDesde, fechaHasta);

        BigDecimal saldoCantidad = saldoInicialCantidad;
        BigDecimal saldoValor = saldoInicialValor;
        BigDecimal totalEntradas = BigDecimal.ZERO;
        BigDecimal totalSalidas = BigDecimal.ZERO;
        BigDecimal totalEntradasBase = BigDecimal.ZERO;
        BigDecimal totalSalidasBase = BigDecimal.ZERO;
        List<AuxiliarInventarioMovimientoResponse> movimientos = new ArrayList<>();
        var valorizacion = new ValorizacionAuxiliar(libro.de(empresaId, productoId), bodegas, fechaDesde, fechaHasta);
        BigDecimal inicialBase = valorizacion.saldoCantidad();
        BigDecimal inicialPromedio = valorizacion.saldoValor();
        var numeros = numerosDe(empresaId, operaciones);

        var rutasPorUbicacion = rutas.de(operaciones.stream().map(o -> o.getUbicacion().getId()).toList());
        for (Operacion operacion : operaciones) {
            BigDecimal precioUnitario = valorSeguro(operacion.getPrecioUnitario());
            BigDecimal valorMovimiento = operacion.getCantidad().multiply(precioUnitario);
            saldoCantidad = saldoCantidad.add(operacion.getCantidad());
            saldoValor = saldoValor.add(valorMovimiento);

            if (esCambioDeUnidad(operacion)) {
                // No es una entrada ni una salida comercial: solo mueve el saldo.
            } else if (operacion.getCantidad().compareTo(BigDecimal.ZERO) > 0) {
                totalEntradas = totalEntradas.add(operacion.getCantidad());
            } else if (operacion.getCantidad().compareTo(BigDecimal.ZERO) < 0) {
                totalSalidas = totalSalidas.add(operacion.getCantidad().abs());
            }

            var paso = valorizacion.avanzar(operacion.getId());
            if (!esCambioDeUnidad(operacion) && paso.cantidadBase() != null) {
                totalEntradasBase = totalEntradasBase.add(paso.cantidadBase().max(BigDecimal.ZERO));
                totalSalidasBase = totalSalidasBase.add(paso.cantidadBase().negate().max(BigDecimal.ZERO));
            }
            movimientos.add(new AuxiliarInventarioMovimientoResponse(
                    operacion.getId(),
                    operacion.getFechaOperacion(),
                    operacion.getContenedor().getId(),
                    operacion.getCodigoBarras(),
                    operacion.getTipoOperacion().getCodigo(),
                    operacion.getTipoReferencia() != null ? operacion.getTipoReferencia().name() : null,
                    operacion.getReferenciaId(),
                    operacion.getCantidad(),
                    precioUnitario,
                    valorMovimiento,
                    saldoCantidad,
                    saldoValor,
                    operacion.getComentarios(),
                    operacion.getUnidad().getId(),
                    operacion.getBodega().getId(),
                    operacion.getUbicacion().getId(),
                    documentoDe(numeros, operacion),
                    paso.cantidadBase(),
                    paso.costoPromedio(),
                    paso.valorPromedio(),
                    paso.saldoCantidadBase(),
                    paso.saldoValorPromedio(),
                    paso.unidadBaseId(),
                    operacion.getCreadoPor(), rutasPorUbicacion.get(operacion.getUbicacion().getId())));
        }

        return new AuxiliarInventarioResponse(
                empresaId,
                productoId,
                bodegaId,
                fechaDesde,
                fechaHasta,
                saldoInicialCantidad,
                saldoInicialValor,
                totalEntradas,
                totalSalidas,
                saldoCantidad,
                saldoValor,
                List.copyOf(movimientos),
                valorizacion.unidadBaseId(),
                inicialBase,
                inicialPromedio,
                valorizacion.saldoCantidad(),
                valorizacion.saldoFinalValor(),
                totalEntradasBase,
                totalSalidasBase);
    }

    private static String documentoDe(Map<TipoReferencia, Map<Long, String>> numeros, Operacion operacion) {
        var deSuTipo = numeros.get(operacion.getTipoReferencia());
        return deSuTipo == null || operacion.getReferenciaId() == null ? null
                : deSuTipo.get(operacion.getReferenciaId());
    }

    private Map<TipoReferencia, Map<Long, String>> numerosDe(Long empresaId, List<Operacion> operaciones) {
        var numeros = new HashMap<TipoReferencia, Map<Long, String>>();
        operaciones.stream()
                .filter(o -> o.getTipoReferencia() != null && o.getReferenciaId() != null)
                .collect(Collectors.groupingBy(Operacion::getTipoReferencia,
                        Collectors.mapping(Operacion::getReferenciaId, Collectors.toSet())))
                .forEach((tipo, ids) -> numeros.put(tipo, documentos.numeros(empresaId, tipo, ids)));
        return numeros;
    }

    @Override
    public PaginaResponse<AuxiliarInventarioResponse> generarAuxiliares(Long empresaId, Long bodegaId, Long sucursalId,
            OffsetDateTime fechaDesde, OffsetDateTime fechaHasta, Pageable pagina) {
        validarRangoFechas(fechaDesde, fechaHasta);
        var bodegas = alcanceBodegas.pedida(empresaId, bodegaId, sucursalId);
        var filas = libro.productos(empresaId, bodegas, fechaDesde, fechaHasta, pagina.getPageSize(),
                        pagina.getOffset()).stream()
                .map(p -> generarAuxiliarInventario(empresaId, p, bodegaId, sucursalId, fechaDesde, fechaHasta))
                .toList();
        return PaginaResponse.de(new PageImpl<>(filas, pagina,
                libro.contarProductos(empresaId, bodegas, fechaDesde, fechaHasta)));
    }

    @Override
    public PaginaResponse<ValorizacionActualResponse> valorizacionPaginada(Long empresaId, Long bodegaId, Long sucursalId,
            Long productoId, Pageable pagina) {
        LocalDate hoy = reloj.hoy();
        var bodegas = alcanceBodegas.pedida(empresaId, bodegaId, sucursalId);
        var filas = existencias.porBodega(empresaId, hoy, bodegas, productoId,
                        new TramoConsulta(pagina.getPageSize(), pagina.getOffset())).stream()
                .map(ReporteInventarioServiceImpl::fila)
                .toList();
        return PaginaResponse.de(new PageImpl<>(filas, pagina,
                existencias.contarPorBodega(empresaId, hoy, bodegas, productoId)));
    }

    private static ValorizacionActualResponse fila(ExistenciaCorte e) {
        return new ValorizacionActualResponse(e.productoId(), e.bodegaId(), e.unidadId(), e.cantidad(),
                e.costoUnitario(), e.cantidad().multiply(e.costoUnitario()));
    }

    private void validarRangoFechas(OffsetDateTime fechaDesde, OffsetDateTime fechaHasta) {
        if (fechaDesde != null && fechaHasta != null && fechaHasta.isBefore(fechaDesde)) {
            throw new OperacionInvalidaException(
                    "fechaHasta no puede ser menor que fechaDesde");
        }
    }

    private static boolean esCambioDeUnidad(Operacion operacion) {
        String tipo = operacion.getTipoOperacion().getCodigo();
        return TipoOperacionCodigo.SALIDA_CAMBIO_UNIDAD.getCodigo().equals(tipo)
                || TipoOperacionCodigo.ENTRADA_CAMBIO_UNIDAD.getCodigo().equals(tipo);
    }

    private BigDecimal valorSeguro(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
