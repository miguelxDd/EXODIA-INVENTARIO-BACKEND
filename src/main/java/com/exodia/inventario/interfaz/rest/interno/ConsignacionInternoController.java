package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.aplicacion.comando.consignacion.LiquidacionConsignacionService;
import com.exodia.inventario.aplicacion.consulta.ConsignacionQueryService;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.interfaz.dto.request.LiquidarConsignacionRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ConsumoConsignacionResponse;
import com.exodia.inventario.interfaz.dto.response.DevueltoConsignacionResponse;
import com.exodia.inventario.interfaz.dto.response.LiquidacionConsignacionResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/interno/v1/consignaciones")
@RequiredArgsConstructor
@Tag(name = "Consignación para Compras")
public class ConsignacionInternoController {

    private final ConsignacionQueryService consultas;
    private final LiquidacionConsignacionService liquidaciones;

    @RequiereAccion("inventario.consignacion.consultar")
    @GetMapping("/consumos")
    @Operation(summary = "Consumos sin liquidar de una bodega de consignación",
            description = "Fechas inclusivas en la hora de El Salvador")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Consumos pendientes"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega inexistente")})
    public ApiResponse<List<ConsumoConsignacionResponse>> consumos(@EmpresaActual Long empresaId,
            @RequestParam @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long proveedorId) {
        return ApiResponse.exitoso(consultas.pendientes(empresaId, bodegaId, desde, hasta, proveedorId));
    }

    @RequiereAccion("inventario.consignacion.consultar")
    @GetMapping("/devoluciones")
    @Operation(summary = "Mercadería consignada que se devolvió al proveedor", description = "No se liquida")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Devoluciones"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega inexistente")})
    public ApiResponse<List<DevueltoConsignacionResponse>> devoluciones(@EmpresaActual Long empresaId,
            @RequestParam @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long proveedorId) {
        return ApiResponse.exitoso(consultas.devueltos(empresaId, bodegaId, desde, hasta, proveedorId));
    }

    @RequiereAccion("inventario.consignacion.liquidar")
    @PostMapping("/liquidaciones")
    @Operation(summary = "Cambiar la propiedad de lo consumido al precio pactado",
            description = "Reconoce el costo y los hechos contables sin mover existencias; idempotente por referencia")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Liquidado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Consumo inexistente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Consumo ya liquidado o referencia reutilizada")})
    public ApiResponse<LiquidacionConsignacionResponse> liquidar(@EmpresaActual Long empresaId,
            @Valid @RequestBody LiquidarConsignacionRequest request) {
        return ApiResponse.exitoso(liquidaciones.liquidar(empresaId, request));
    }
}
