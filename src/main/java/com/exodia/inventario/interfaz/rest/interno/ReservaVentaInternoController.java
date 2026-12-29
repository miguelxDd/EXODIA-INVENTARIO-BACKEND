package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.comando.ReservaVentaService;
import com.exodia.inventario.interfaz.dto.request.ReservarVentaRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ReservasVentaResponse;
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
@RequestMapping("/interno/v1/reservas/ventas")
@RequiredArgsConstructor
public class ReservaVentaInternoController {
    private final ReservaVentaService reservas;

    @RequiereAccion("inventario.reserva_venta.gestionar")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReservasVentaResponse> reservar(@EmpresaActual Long empresaId,
                                                       @Valid @RequestBody ReservarVentaRequest request) {
        return ApiResponse.exitoso(reservas.reservar(empresaId, request), "Stock reservado");
    }

    @RequiereAccion("inventario.reserva_venta.gestionar")
    @PostMapping("/{ventaId}/liberar")
    public ApiResponse<ReservasVentaResponse> liberar(@EmpresaActual Long empresaId, @EnAlcance(RecursoBodega.RESERVAS_VENTA) @PathVariable Long ventaId) {
        return ApiResponse.exitoso(reservas.liberar(empresaId, ventaId), "Reservas liberadas");
    }

    @RequiereAccion("inventario.reserva_venta.gestionar")
    @GetMapping("/{ventaId}")
    public ApiResponse<ReservasVentaResponse> consultar(@EmpresaActual Long empresaId, @EnAlcance(RecursoBodega.RESERVAS_VENTA) @PathVariable Long ventaId) {
        return ApiResponse.exitoso(reservas.consultar(empresaId, ventaId));
    }
}
