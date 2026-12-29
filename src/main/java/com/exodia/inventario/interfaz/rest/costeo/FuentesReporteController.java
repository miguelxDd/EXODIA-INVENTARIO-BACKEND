package com.exodia.inventario.interfaz.rest.costeo;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.interfaz.rest.acceso.FuenteInterna;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.consulta.FuentesReporteQueryService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.InventarioFisicoResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.interfaz.dto.response.RegistroControlResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping({"/api/v1/fuentes-reporte", "/interno/v1/fuentes-reporte"})
@RequiredArgsConstructor
@Tag(name = "Fuentes de reporte", description = "Datos para Reportes: registro de control y F-983")
public class FuentesReporteController {

    private final FuentesReporteQueryService fuentes;

    @RequiereAccion("inventario.fuente_reporte.consultar")
    @FuenteInterna(valorizada = true)
    @GetMapping("/registro-control")
    @Operation(summary = "Registro de control de inventarios (art. 142-A)",
            description = "Sin movimientos internos. Con bodegaId incluye los traslados de esa bodega.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Filas del registro"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Rango invalido")
    })
    public ApiResponse<PaginaResponse<RegistroControlResponse>> registroControl(
            @EmpresaActual Long empresaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long productoId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "200") int size) {
        return ApiResponse.exitoso(
                fuentes.registroControl(empresaId, desde, hasta, productoId, bodegaId, sucursalId, page, size));
    }

    @RequiereAccion("inventario.fuente_reporte.consultar")
    @FuenteInterna(valorizada = true)
    @GetMapping("/inventario-fisico")
    @Operation(summary = "Inventario fisico a una fecha (F-983)")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Una fila por producto")
    })
    public ApiResponse<PaginaResponse<InventarioFisicoResponse>> inventarioFisico(
            @EmpresaActual Long empresaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaCorte,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "200") int size) {
        return ApiResponse.exitoso(fuentes.inventarioFisico(empresaId, fechaCorte, bodegaId, sucursalId, page, size));
    }
}
