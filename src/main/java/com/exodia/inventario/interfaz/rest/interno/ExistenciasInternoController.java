package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.comando.BodegaService;
import com.exodia.inventario.aplicacion.comando.UnidadService;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.BodegaResponse;
import com.exodia.inventario.interfaz.dto.response.ContenedorStockResponse;
import com.exodia.inventario.interfaz.dto.response.DisponibleProductoResponse;
import com.exodia.inventario.interfaz.dto.response.UnidadResponse;
import com.exodia.inventario.interfaz.mapper.StockMapper;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Hidden;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
@RequestMapping("/interno/v1")
@RequiredArgsConstructor
public class ExistenciasInternoController {
    private final BodegaService bodegas;
    private final UnidadService unidades;
    private final StockQueryService existencias;
    private final StockMapper mapper;

    @RequiereAccion("inventario.disponibilidad.consultar")
    @GetMapping("/bodegas/{id}")
    public ApiResponse<BodegaResponse> bodega(@EmpresaActual Long empresaId, @EnAlcance(RecursoBodega.BODEGA) @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean incluirDesactivadas) {
        return ApiResponse.exitoso(incluirDesactivadas
                ? bodegas.obtenerAunDesactivada(empresaId, id) : bodegas.obtenerPorId(empresaId, id));
    }

    @RequiereAccion("inventario.disponibilidad.consultar")
    @GetMapping("/unidades/{id}")
    public ApiResponse<UnidadResponse> unidad(@EmpresaActual Long empresaId, @PathVariable Long id) {
        return ApiResponse.exitoso(unidades.obtenerPorId(empresaId, id));
    }

    @RequiereAccion("inventario.disponibilidad.consultar")
    @GetMapping("/stock/disponible-fefo")
    public ApiResponse<List<ContenedorStockResponse>> disponibles(@EmpresaActual Long empresaId,
            @RequestParam Long productoId, @EnAlcance(RecursoBodega.BODEGA) @RequestParam Long bodegaId,
            @RequestParam(required = false) Long unidadId) {
        return ApiResponse.exitoso(mapper.toResponseList(
                existencias.obtenerContenedoresVendiblesFEFO(empresaId, productoId, bodegaId, unidadId)));
    }

    @RequiereAccion("inventario.disponibilidad.consultar")
    @GetMapping("/stock/disponible-por-producto")
    public ApiResponse<List<DisponibleProductoResponse>> disponiblePorProducto(@EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam Long bodegaId,
            @RequestParam("productoId") List<Long> productoIds) {
        return ApiResponse.exitoso(mapper.toDisponibles(
                existencias.obtenerDisponiblePorProducto(empresaId, productoIds, bodegaId)));
    }
}
