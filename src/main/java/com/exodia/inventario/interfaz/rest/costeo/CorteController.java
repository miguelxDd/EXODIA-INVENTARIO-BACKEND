package com.exodia.inventario.interfaz.rest.costeo;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.interfaz.rest.acceso.FuenteInterna;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.consulta.FuentesReporteQueryService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ExistenciaCorteResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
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
@RequestMapping({"/api/v1/existencias", "/interno/v1/existencias"})
@RequiredArgsConstructor
@Tag(name = "Existencias a fecha", description = "Existencias valorizadas a una fecha de corte")
public class CorteController {

    private final FuentesReporteQueryService consultas;

    @RequiereAccion("inventario.stock.consultar")
    @FuenteInterna(valorizada = true)
    @GetMapping("/corte")
    @Operation(summary = "Existencias a una fecha", description = "Cantidad en unidad base y costo promedio a esa fecha")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Existencias por producto")
    })
    public ApiResponse<PaginaResponse<ExistenciaCorteResponse>> corte(
            @EmpresaActual Long empresaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) Long productoId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "200") int size,
            @io.swagger.v3.oas.annotations.Parameter(description = "bodega: una fila por producto y bodega")
            @RequestParam(required = false) String desglose) {
        return ApiResponse.exitoso(consultas.corte(empresaId, fecha, bodegaId, productoId, sucursalId, page, size,
                "bodega".equalsIgnoreCase(desglose)));
    }
}
