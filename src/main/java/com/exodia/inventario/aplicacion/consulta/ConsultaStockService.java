package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.interfaz.dto.response.ContenedorConsolidadoResponse;
import com.exodia.inventario.interfaz.dto.response.SalidasContenedorResponse;
import com.exodia.inventario.interfaz.dto.response.TotalStockResponse;
import com.exodia.inventario.repository.contenedor.ConsultaStockRepository;
import com.exodia.inventario.repository.projection.ContenedorConsolidado;
import com.exodia.inventario.repository.projection.FiltroStock;
import com.exodia.inventario.repository.projection.ProductoBodegaStockProjection;
import com.exodia.inventario.repository.projection.TotalStock;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConsultaStockService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final ConsultaStockRepository consultas;
    private final StockQueryService stock;
    private final ProductoAdapter productos;
    private final EvaluadorSalidas evaluador;

    public Page<ContenedorConsolidadoResponse> consolidado(Long empresaId, FiltroStock pedido, Long sucursalId,
                                                           Pageable pagina) {
        var filtro = acotado(empresaId, pedido, sucursalId);
        List<ContenedorConsolidado> filas =
                consultas.buscar(empresaId, filtro, pagina.getPageSize(), pagina.getOffset());
        var fichas = filas.isEmpty() ? java.util.Map.<Long, ProductoAdapter.Ficha>of() : productos.describir(empresaId,
                filas.stream().map(ContenedorConsolidado::productoId).collect(Collectors.toSet()));
        var salidas = evaluador.evaluar(empresaId, filas.stream().collect(Collectors.toMap(
                ContenedorConsolidado::contenedorId,
                f -> f.stockCantidad().subtract(f.cantidadReservada()))));
        var contenido = filas.stream()
                .map(f -> responder(f, fichas.get(f.productoId()), salidas.get(f.contenedorId()))).toList();
        return new PageImpl<>(contenido, pagina, consultas.totalizar(empresaId, filtro).contenedores());
    }

    public TotalStockResponse total(Long empresaId, FiltroStock pedido, Long sucursalId) {
        var filtro = acotado(empresaId, pedido, sucursalId);
        TotalStock total = consultas.totalizar(empresaId, filtro);
        return new TotalStockResponse(total.contenedores(), total.valorTotal());
    }

    public List<ProductoBodegaStockProjection> agrupado(Long empresaId, Set<Long> pedidas, Set<Long> productoIds) {
        var bodegaIds = alcanceBodegas.acotar(empresaId, pedidas);
        return stock.obtenerStockPorProductoBodega(empresaId, unico(bodegaIds), unico(productoIds)).stream()
                .filter(f -> bodegaIds.isEmpty() || bodegaIds.contains(f.getBodegaId()))
                .filter(f -> productoIds.isEmpty() || productoIds.contains(f.getProductoId()))
                .toList();
    }

    private FiltroStock acotado(Long empresaId, FiltroStock f, Long sucursalId) {
        var pedidas = f.bodegaIds() == null ? Set.<Long>of() : Set.copyOf(f.bodegaIds());
        return new FiltroStock(alcanceBodegas.acotar(empresaId, pedidas, sucursalId), f.productoIds(), f.proveedorId(),
                f.ubicacionId(), f.codigoBarras(), f.numeroLote());
    }

    private static Long unico(Set<Long> ids) {
        return ids.size() == 1 ? ids.iterator().next() : null;
    }

    private static ContenedorConsolidadoResponse responder(ContenedorConsolidado f, ProductoAdapter.Ficha ficha,
                                                           SalidasContenedorResponse salidas) {
        return new ContenedorConsolidadoResponse(f.contenedorId(), f.codigoBarras(), f.productoId(), f.proveedorId(),
                f.unidadId(), f.bodegaId(), f.ubicacionId(), f.precioUnitario(), f.numeroLote(), f.fechaVencimiento(),
                f.estadoCodigo(), f.stockCantidad(), f.cantidadReservada(),
                f.stockCantidad().subtract(f.cantidadReservada()).max(java.math.BigDecimal.ZERO),
                f.stockCantidad().multiply(f.precioUnitario()),
                ficha == null ? null : ficha.sku(), ficha == null ? null : ficha.nombre(), f.sscc(), salidas,
                f.consignanteId());
    }
}
