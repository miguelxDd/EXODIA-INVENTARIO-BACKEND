package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.comando.salida.FiltroVendible;

import com.exodia.inventario.aplicacion.consulta.SaldoEnUnidad;
import com.exodia.inventario.exception.ConversionNoEncontradaException;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import lombok.extern.slf4j.Slf4j;

import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.domain.servicio.CalculadorStock;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.projection.DisponibleProducto;
import com.exodia.inventario.util.InventarioConstantes;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.contenedor.OperacionRepository;
import com.exodia.inventario.repository.contenedor.ReservaRepository;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import com.exodia.inventario.repository.projection.ProductoBodegaStockProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Implementacion del servicio de consultas de stock.
 * Todas las operaciones son de solo lectura.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class StockQueryServiceImpl implements StockQueryService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final OperacionRepository operacionRepository;
    private final ContenedorRepository contenedorRepository;
    private final ReservaRepository reservaRepository;
    private final CalculadorStock calculadorStock;
    private final ConfiguracionEmpresaService configuracionEmpresaService;
    private final SaldoEnUnidad saldoEnUnidad;
    private final FiltroVendible filtroVendible;
    private final ProductoAdapter productoAdapter;
    private final com.exodia.inventario.aplicacion.consulta.Rotulos rotulos;

    @Override
    public BigDecimal obtenerStockContenedor(Long contenedorId) {
        return operacionRepository.obtenerStockPorContenedor(contenedorId);
    }

    @Override
    public BigDecimal obtenerStockContenedorPorEmpresa(Long empresaId, Long contenedorId) {
        contenedorRepository.findById(contenedorId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", contenedorId));
        return operacionRepository.obtenerStockPorContenedor(contenedorId);
    }

    @Override
    public BigDecimal obtenerStockPorBarcode(Long empresaId, String codigoBarras) {
        return operacionRepository.obtenerStockPorBarcode(empresaId, codigoBarras);
    }

    @Override
    public BigDecimal obtenerStockPorProductoYBodega(Long empresaId, Long productoId, Long bodegaId) {
        var saldos = operacionRepository.findStockPorProductoYBodega(empresaId, bodegaId, productoId);
        if (saldos.size() <= 1) {
            return saldos.stream().map(ProductoBodegaStockProjection::getStockCantidad)
                    .findFirst().orElse(BigDecimal.ZERO);
        }
        Long base = productoAdapter.unidadBase(empresaId, productoId);
        return saldoEnUnidad.sumar(empresaId, productoId, saldos, base, (origen, destino) -> {
            throw new ConversionNoEncontradaException(
                    rotulos.unidad(empresaId, origen), rotulos.unidad(empresaId, destino));
        });
    }

    @Override
    public BigDecimal obtenerStockPorProductoYBodegaEnUnidad(Long empresaId, Long productoId, Long bodegaId,
                                                             Long unidadId) {
        var saldos = operacionRepository.findStockPorProductoYBodega(empresaId, bodegaId, productoId);
        return saldoEnUnidad.sumar(empresaId, productoId, saldos, unidadId, (origen, destino) ->
                log.warn("Sin conversion de la unidad {} a la {}: el saldo del producto {} no la incluye",
                        origen, destino, productoId));
    }

    @Override
    public List<ProductoBodegaStockProjection> obtenerStockPorProductoBodega(Long empresaId,
                                                                             Long bodegaId,
                                                                             Long productoId) {
        return operacionRepository.findStockPorProductoYBodega(empresaId, bodegaId, productoId);
    }

    @Override
    public List<ContenedorStockProjection> obtenerContenedoresDisponiblesFEFO(Long empresaId,
                                                                              Long productoId,
                                                                              Long bodegaId,
                                                                              Long unidadId) {
        return operacionRepository.findContenedoresDisponiblesFEFO(empresaId, productoId, bodegaId, unidadId);
    }

    @Override
    public List<ContenedorStockProjection> obtenerContenedoresDisponiblesFIFO(Long empresaId,
                                                                              Long productoId,
                                                                              Long bodegaId,
                                                                              Long unidadId) {
        return operacionRepository.findContenedoresDisponiblesFIFO(empresaId, productoId, bodegaId, unidadId);
    }

    @Override
    public List<ContenedorStockProjection> obtenerContenedoresProximosAVencer(Long empresaId, Long bodegaId) {
        ConfiguracionEmpresa config = configuracionEmpresaService.obtenerEntidadOCrear(empresaId);
        var visibles = alcanceBodegas.visibles(empresaId);
        return operacionRepository.findContenedoresProximosAVencer(
                        empresaId, bodegaId, config.getDiasAlertaVencimiento()).stream()
                .filter(c -> visibles.isEmpty() || visibles.contains(c.getBodegaId()))
                .toList();
    }

    @Override
    public BigDecimal obtenerCostoPromedioPonderado(Long empresaId, Long productoId, Long bodegaId) {
        return operacionRepository.obtenerCostoPromedioPonderado(empresaId, productoId);
    }

    @Override
    public BigDecimal obtenerCantidadReservada(Long contenedorId) {
        return reservaRepository.obtenerCantidadReservada(contenedorId);
    }

    @Override
    public BigDecimal obtenerStockDisponible(Long contenedorId) {
        BigDecimal stockTotal = obtenerStockContenedor(contenedorId);
        BigDecimal cantidadReservada = obtenerCantidadReservada(contenedorId);
        return calculadorStock.calcularStockDisponible(stockTotal, cantidadReservada);
    }

    @Override
    @Transactional
    public List<DisponibleProducto> obtenerDisponiblePorProducto(Long empresaId, Collection<Long> productoIds,
                                                                 Long bodegaId) {
        if (productoIds.isEmpty() || productoIds.size() > InventarioConstantes.MAX_PRODUCTOS_POR_CONSULTA) {
            throw new OperacionInvalidaException("Pide entre 1 y "
                    + InventarioConstantes.MAX_PRODUCTOS_POR_CONSULTA + " productos");
        }
        record Clave(Long productoId, Long unidadId) {}
        var totales = new LinkedHashMap<Clave, BigDecimal>();
        filtroVendible.filtrar(empresaId, operacionRepository.findContenedoresDisponiblesFEFOPorProductos(
                        empresaId, productoIds, bodegaId, null))
                .forEach(c -> totales.merge(new Clave(c.getProductoId(), c.getUnidadId()),
                        c.getStockCantidad().subtract(c.getCantidadReservada()), BigDecimal::add));
        return totales.entrySet().stream()
                .map(t -> new DisponibleProducto(t.getKey().productoId(), t.getKey().unidadId(), t.getValue()))
                .toList();
    }

    @Override
    public List<ContenedorStockProjection> obtenerContenedoresVendiblesFEFO(Long empresaId, Long productoId,
                                                                           Long bodegaId, Long unidadId) {
        return filtroVendible.filtrar(empresaId,
                operacionRepository.findContenedoresDisponiblesFEFO(empresaId, productoId, bodegaId, unidadId));
    }
}
