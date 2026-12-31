package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import com.exodia.inventario.repository.projection.ProductoBodegaStockProjection;

import java.math.BigDecimal;
import com.exodia.inventario.repository.projection.DisponibleProducto;
import java.util.Collection;
import java.util.List;

public interface StockQueryService {

    BigDecimal obtenerStockContenedor(Long contenedorId);

    BigDecimal obtenerStockContenedorPorEmpresa(Long empresaId, Long contenedorId);

    BigDecimal obtenerStockPorBarcode(Long empresaId, String codigoBarras);

    BigDecimal obtenerStockPorProductoYBodega(Long empresaId, Long productoId, Long bodegaId);

    /** Suma solo lo que está en la unidad dada o se puede convertir a ella. */
    BigDecimal obtenerStockPorProductoYBodegaEnUnidad(Long empresaId, Long productoId, Long bodegaId, Long unidadId);

    List<ProductoBodegaStockProjection> obtenerStockPorProductoBodega(Long empresaId,
                                                                      Long bodegaId,
                                                                      Long productoId);

    List<DisponibleProducto> obtenerDisponiblePorProducto(Long empresaId, Collection<Long> productoIds, Long bodegaId);

    List<ContenedorStockProjection> obtenerContenedoresDisponiblesFEFO(Long empresaId,
                                                                       Long productoId,
                                                                       Long bodegaId,
                                                               Long unidadId);

    List<ContenedorStockProjection> obtenerContenedoresDisponiblesFIFO(Long empresaId,
                                                                       Long productoId,
                                                                       Long bodegaId,
                                                               Long unidadId);

    List<ContenedorStockProjection> obtenerContenedoresProximosAVencer(Long empresaId, Long bodegaId);

    BigDecimal obtenerCostoPromedioPonderado(Long empresaId, Long productoId, Long bodegaId);

    BigDecimal obtenerCantidadReservada(Long contenedorId);

    BigDecimal obtenerStockDisponible(Long contenedorId);

    List<ContenedorStockProjection> obtenerContenedoresVendiblesFEFO(Long empresaId, Long productoId,
                                                                    Long bodegaId, Long unidadId);
}
