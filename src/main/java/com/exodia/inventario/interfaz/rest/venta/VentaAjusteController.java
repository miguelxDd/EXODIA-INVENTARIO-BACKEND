package com.exodia.inventario.interfaz.rest.venta;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.consulta.SalidaVentaQueryService;
import com.exodia.inventario.interfaz.dto.response.SalidaVentaResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.security.access.prepost.PreAuthorize;
import com.exodia.inventario.aplicacion.comando.VentaAjusteService;
import com.exodia.inventario.interfaz.dto.request.CrearAjusteVentaRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/ventas-ajustes")
@RequiredArgsConstructor
@Tag(name = "Ventas Ajustes", description = "Salida de inventario por ventas facturadas")
public class VentaAjusteController {

    private final ComandoUnico comandos;

    private final VentaAjusteService ventaAjusteService;

    private final SalidaVentaQueryService salidas;

    @GetMapping("/salidas/{ventaId}")
    @Operation(summary = "Salida registrada de una venta")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Salida encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "La venta no tiene salida")
    })
    public ApiResponse<SalidaVentaResponse> salida(
            @EmpresaActual Long empresaId, @EnAlcance(RecursoBodega.SALIDA_VENTA) @PathVariable Long ventaId) {
        return ApiResponse.exitoso(salidas.consultar(empresaId, ventaId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_inventario') and hasAuthority('ADMIN_EMPRESA')")
    @Operation(summary = "Ajustar inventario por venta facturada",
            description = "Salida manual, solo para administradores, con la politica FEFO o FIFO; Ventas despacha por la ruta interna")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201", description = "Ajuste por venta creado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403", description = "No es administrador de la empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404", description = "Entidad no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "422", description = "Stock insuficiente")
    })
    public ResponseEntity<ApiResponse<AjusteResponse>> crear(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearAjusteVentaRequest request) {
        AjusteResponse response = comandos.ejecutar(empresaId, "AJUSTE_VENTA", request.ventaId().toString(), request,
                AjusteResponse.class, () -> ventaAjusteService.crear(empresaId, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Ajuste por venta facturada creado exitosamente"));
    }
}
