package com.exodia.inventario.interfaz.rest.inventario;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.interfaz.rest.acceso.FuenteInterna;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.consulta.ExistenciasAlcanceQueryService.Pagina;
import com.exodia.inventario.aplicacion.consulta.ExistenciasLoteQueryService;
import com.exodia.inventario.domain.enums.EstadoVencimientoLote;
import com.exodia.inventario.interfaz.dto.response.ExistenciasPorLoteResponse;
import com.exodia.inventario.repository.projection.FiltroPorLote;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ContenedorStockResponse;
import com.exodia.inventario.interfaz.dto.response.DisponibleProductoResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.interfaz.dto.response.ProductoBodegaStockResponse;
import com.exodia.inventario.interfaz.mapper.StockMapper;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import com.exodia.inventario.repository.projection.ProductoBodegaStockProjection;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import com.exodia.inventario.aplicacion.consulta.ConsultaStockService;
import com.exodia.inventario.interfaz.dto.response.ContenedorConsolidadoResponse;
import com.exodia.inventario.interfaz.dto.response.TotalStockResponse;
import com.exodia.inventario.repository.projection.FiltroStock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.exodia.inventario.util.InventarioConstantes.MAX_RESULTADOS_PAGINA;
import static com.exodia.inventario.util.InventarioConstantes.TAMANIO_PAGINA_DEFAULT;

@RestController
@RequiredArgsConstructor
@Tag(name = "Stock", description = "Consultas de stock de inventario")
public class StockController {

    private static final String RUTA = "/api/v1/inventario/stock";

    private final StockQueryService stockQueryService;
    private final com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService configuracion;
    private final StockMapper stockMapper;
    private final com.exodia.inventario.aplicacion.consulta.CostoQueryService costos;
    private final ConsultaStockService consultaStockService;
    private final ExistenciasLoteQueryService existenciasPorLote;

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping(RUTA + "/contenedor/{contenedorId}")
    @Operation(summary = "Stock de un contenedor", description = "Obtiene el stock total calculado de un contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Stock del contenedor"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado")
    })
    public ResponseEntity<ApiResponse<BigDecimal>> stockPorContenedor(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @PathVariable Long contenedorId) {
        BigDecimal stock = stockQueryService.obtenerStockContenedorPorEmpresa(empresaId, contenedorId);
        return ResponseEntity.ok(ApiResponse.exitoso(stock));
    }

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping(RUTA + "/barcode/{codigoBarras}")
    @Operation(summary = "Stock por codigo de barras", description = "Obtiene el stock total por codigo de barras del contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Stock por barcode")
    })
    public ResponseEntity<ApiResponse<BigDecimal>> stockPorBarcode(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR_CODIGO) @PathVariable String codigoBarras) {
        BigDecimal stock = stockQueryService.obtenerStockPorBarcode(empresaId, codigoBarras);
        return ResponseEntity.ok(ApiResponse.exitoso(stock));
    }

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping(RUTA + "/producto-bodega")
    @Operation(summary = "Stock por producto y bodega", description = "Saldo del producto en la bodega. Con unidadId se expresa en esa unidad; "
            + "sin ella, si hay saldos en varias unidades se convierten a la unidad base")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Stock por producto y bodega")
    })
    public ResponseEntity<ApiResponse<BigDecimal>> stockPorProductoYBodega(
            @EmpresaActual Long empresaId,
            @RequestParam Long productoId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam Long bodegaId,
            @RequestParam(required = false) Long unidadId) {
        BigDecimal stock = unidadId == null
                ? stockQueryService.obtenerStockPorProductoYBodega(empresaId, productoId, bodegaId)
                : stockQueryService.obtenerStockPorProductoYBodegaEnUnidad(empresaId, productoId, bodegaId, unidadId);
        return ResponseEntity.ok(ApiResponse.exitoso(stock));
    }

    @RequiereAccion("inventario.stock.consultar")
    @FuenteInterna
    @GetMapping({RUTA + "/consolidado", "/interno/v1/stock/consolidado"})
    @Operation(summary = "Stock consolidado", description = "Consulta consolidada de stock con filtros opcionales, paginada")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Stock consolidado paginado")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<ContenedorConsolidadoResponse>>> stockConsolidado(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) String codigoBarras,
            @RequestParam(required = false) String numeroLote,
            @EnAlcance(RecursoBodega.UBICACION) @RequestParam(required = false) Long ubicacionId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) List<Long> bodegaIds,
            @RequestParam(required = false) List<Long> productoIds,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "" + TAMANIO_PAGINA_DEFAULT) int tamanio) {
        Pageable pageable = PageRequest.of(pagina, Math.min(tamanio, MAX_RESULTADOS_PAGINA));
        var filtro = new FiltroStock(unir(bodegaId, bodegaIds), unir(productoId, productoIds), proveedorId,
                ubicacionId, codigoBarras, numeroLote);
        return ResponseEntity.ok(ApiResponse.exitoso(
                PaginaResponse.de(consultaStockService.consolidado(empresaId, filtro, sucursalId, pageable))));
    }

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping(RUTA + "/consolidado/total")
    @Operation(summary = "Totales del stock consolidado", description = "Numero de contenedores y valor total con los mismos filtros")
    @ApiResponses(@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Totales"))
    public ResponseEntity<ApiResponse<TotalStockResponse>> totalConsolidado(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) String codigoBarras,
            @RequestParam(required = false) String numeroLote,
            @EnAlcance(RecursoBodega.UBICACION) @RequestParam(required = false) Long ubicacionId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) List<Long> bodegaIds,
            @RequestParam(required = false) List<Long> productoIds) {
        var filtro = new FiltroStock(unir(bodegaId, bodegaIds), unir(productoId, productoIds), proveedorId,
                ubicacionId, codigoBarras, numeroLote);
        return ResponseEntity.ok(ApiResponse.exitoso(consultaStockService.total(empresaId, filtro, sucursalId)));
    }

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping(RUTA + "/por-lote")
    @Operation(summary = "Existencias por lote y bodega",
            description = "Una fila por lote, bodega y unidad, ordenada por vencimiento. numeroLote busca por texto contenido. "
                    + "Los totales van por unidad. Con incluirAgotados tambien salen los lotes sin saldo")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Existencias por lote"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Estado no valido")
    })
    public ResponseEntity<ApiResponse<ExistenciasPorLoteResponse>> porLote(
            @EmpresaActual Long empresaId,
            @RequestParam(required = false) List<Long> loteId,
            @RequestParam(required = false) Long productoId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) String numeroLote,
            @RequestParam(required = false) EstadoVencimientoLote estado,
            @RequestParam(required = false) Integer diasAviso,
            @RequestParam(defaultValue = "false") boolean incluirAgotados,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "" + TAMANIO_PAGINA_DEFAULT) int tamanio) {
        var filtro = new FiltroPorLote(unir(null, loteId), productoId, bodegaId,
                numeroLote == null || numeroLote.isBlank() ? null : numeroLote.strip(), estado,
                Math.clamp(diasAviso != null ? diasAviso
                        : configuracion.obtenerEntidadOCrear(empresaId).getDiasAlertaVencimiento(), 0, 3650),
                incluirAgotados);
        return ResponseEntity.ok(ApiResponse.exitoso(existenciasPorLote.porLote(empresaId, filtro,
                new Pagina(Math.max(pagina, 0), Math.clamp(tamanio, 1, MAX_RESULTADOS_PAGINA)))));
    }

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping(RUTA + "/agrupado")
    @Operation(summary = "Stock agrupado por producto-bodega", description = "Compara uno o varios productos contra una o varias bodegas")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Stock agrupado")
    })
    public ResponseEntity<ApiResponse<List<ProductoBodegaStockResponse>>> stockAgrupado(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long productoId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) List<Long> bodegaIds,
            @RequestParam(required = false) List<Long> productoIds) {
        List<ProductoBodegaStockResponse> response = costos.conCostoPromedio(empresaId,
                stockMapper.toProductoBodegaResponseList(
                        consultaStockService.agrupado(empresaId, unir(bodegaId, bodegaIds), unir(productoId, productoIds))));
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping(RUTA + "/proximos-a-vencer")
    @Operation(summary = "Contenedores proximos a vencer",
            description = "Contenedores con stock cuya fecha de vencimiento esta dentro del umbral configurado (diasAlertaVencimiento)")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Contenedores proximos a vencer")
    })
    public ResponseEntity<ApiResponse<List<ContenedorStockResponse>>> proximosAVencer(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId) {
        List<ContenedorStockProjection> projections =
                stockQueryService.obtenerContenedoresProximosAVencer(empresaId, bodegaId);
        List<ContenedorStockResponse> response = stockMapper.toResponseList(projections);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping(RUTA + "/disponible-fefo")
    @Operation(summary = "Contenedores disponibles FEFO",
            description = "Contenedores que una salida podria usar, ordenados por fecha de vencimiento ASC")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Contenedores FEFO")
    })
    public ResponseEntity<ApiResponse<List<ContenedorStockResponse>>> disponiblesFEFO(
            @EmpresaActual Long empresaId,
            @RequestParam Long productoId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam Long bodegaId,
            @RequestParam(required = false) Long unidadId) {
        List<ContenedorStockProjection> projections =
                stockQueryService.obtenerContenedoresVendiblesFEFO(empresaId, productoId, bodegaId, unidadId);
        List<ContenedorStockResponse> response = stockMapper.toResponseList(projections);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping(RUTA + "/disponible-por-producto")
    @Operation(summary = "Disponible vendible de varios productos",
            description = "Por producto y unidad, sin reservas ni lotes no vendibles, para hasta 100 productos de "
                    + "una bodega. Los productos sin existencias no aparecen")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Disponibles"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Sin productos o demasiados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega ajena o fuera del alcance")
    })
    public ResponseEntity<ApiResponse<List<DisponibleProductoResponse>>> disponiblePorProducto(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam Long bodegaId,
            @RequestParam("productoId") List<Long> productoIds) {
        return ResponseEntity.ok(ApiResponse.exitoso(stockMapper.toDisponibles(
                stockQueryService.obtenerDisponiblePorProducto(empresaId, productoIds, bodegaId))));
    }

    private static Set<Long> unir(Long uno, List<Long> varios) {
        Set<Long> ids = new HashSet<>(varios == null ? List.of() : varios);
        if (uno != null) {
            ids.add(uno);
        }
        return ids;
    }
}
