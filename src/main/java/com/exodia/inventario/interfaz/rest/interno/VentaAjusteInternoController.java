package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.VentaAjusteService;
import com.exodia.inventario.aplicacion.consulta.SalidaVentaQueryService;
import com.exodia.inventario.interfaz.dto.request.CrearAjusteVentaRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.SalidaVentaResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
@RequestMapping("/interno/v1/ventas-ajustes")
@RequiredArgsConstructor
public class VentaAjusteInternoController {
    private final ComandoUnico comandos;
    private final VentaAjusteService ventaAjusteService;
    private final SalidaVentaQueryService salidas;

    @RequiereAccion("inventario.salida_venta.consultar")
    @GetMapping("/salidas/{ventaId}")
    public ApiResponse<SalidaVentaResponse> salida(@EmpresaActual Long empresaId, @EnAlcance(RecursoBodega.SALIDA_VENTA) @PathVariable Long ventaId) {
        return ApiResponse.exitoso(salidas.consultar(empresaId, ventaId));
    }

    @RequiereAccion("inventario.salida_venta.registrar")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AjusteResponse> crear(@EmpresaActual Long empresaId,
                                             @Valid @RequestBody CrearAjusteVentaRequest request) {
        AjusteResponse response = comandos.ejecutar(empresaId, "AJUSTE_VENTA", request.ventaId().toString(), request,
                AjusteResponse.class, () -> ventaAjusteService.crear(empresaId, request));
        return ApiResponse.exitoso(response, "Ajuste por venta facturada creado exitosamente");
    }
}
