package com.exodia.inventario.interfaz.rest.catalogo;

import com.exodia.inventario.aplicacion.comando.SucursalPendienteService;
import com.exodia.inventario.aplicacion.consulta.SucursalPendienteQueryService;
import com.exodia.inventario.interfaz.dto.request.AsignarSucursalRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.BodegaPendienteResponse;
import com.exodia.inventario.interfaz.dto.response.BodegaResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/bodegas")
@RequiredArgsConstructor
@Tag(name = "Bodegas", description = "Bodegas de la empresa")
public class SucursalPendienteController {

    private final SucursalPendienteService asignaciones;
    private final SucursalPendienteQueryService consultas;

    @RequiereAccion("inventario.bodega.asignar_sucursal")
    @GetMapping("/sucursal-pendiente")
    @Operation(summary = "Bodegas sin sucursal",
            description = "Para el aviso a quien administra. Incluye las inactivas y no depende de la sucursal activa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Pendientes"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Sin permiso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "Sin alcance sobre toda la empresa")
    })
    public ApiResponse<List<BodegaPendienteResponse>> pendientes(@EmpresaActual Long empresaId) {
        return ApiResponse.exitoso(consultas.pendientes(empresaId));
    }

    @RequiereAccion("inventario.bodega.asignar_sucursal")
    @PostMapping("/{id}/sucursal")
    @Operation(summary = "Asignar sucursal pendiente", description = "Primera asignación; se permite con existencias")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Asignada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Falta la sucursal"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Sin permiso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "Bodega inexistente o sin alcance sobre toda la empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                    description = "INV-SUC-004: la bodega ya tiene otra sucursal"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422",
                    description = "INV-SUC-001: la sucursal no existe o no está activa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
                    description = "INV-SUC-003: no se puede consultar la sucursal")
    })
    public ApiResponse<BodegaResponse> asignar(@EmpresaActual Long empresaId, @PathVariable Long id,
                                               @Valid @RequestBody AsignarSucursalRequest request) {
        return ApiResponse.exitoso(asignaciones.asignar(empresaId, id, request.sucursalId()),
                "Sucursal asignada");
    }
}
