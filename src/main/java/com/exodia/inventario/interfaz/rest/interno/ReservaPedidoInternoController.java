package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.comando.ReservaVentaService;
import com.exodia.inventario.interfaz.dto.request.ReservarPedidoRequest;
import com.exodia.inventario.interfaz.dto.request.TraspasarReservaRequest;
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
@RequestMapping("/interno/v1/reservas/pedidos")
@RequiredArgsConstructor
public class ReservaPedidoInternoController {
    private final ReservaVentaService reservas;

    @RequiereAccion("inventario.reserva_venta.gestionar")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReservasVentaResponse> reservar(@EmpresaActual Long empresaId,
                                                       @Valid @RequestBody ReservarPedidoRequest request) {
        return ApiResponse.exitoso(reservas.reservarPedido(empresaId, request), "Stock reservado");
    }

    @RequiereAccion("inventario.reserva_venta.gestionar")
    @PostMapping("/{pedidoId}/liberar")
    public ApiResponse<ReservasVentaResponse> liberar(@EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.RESERVAS_PEDIDO) @PathVariable Long pedidoId) {
        return ApiResponse.exitoso(reservas.liberarPedido(empresaId, pedidoId), "Reservas liberadas");
    }

    @RequiereAccion("inventario.reserva_venta.gestionar")
    @GetMapping("/{pedidoId}")
    public ApiResponse<ReservasVentaResponse> consultar(@EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.RESERVAS_PEDIDO) @PathVariable Long pedidoId) {
        return ApiResponse.exitoso(reservas.consultarPedido(empresaId, pedidoId));
    }

    @RequiereAccion("inventario.reserva_venta.gestionar")
    @PostMapping("/{pedidoId}/traspaso")
    public ApiResponse<ReservasVentaResponse> traspasar(@EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.RESERVAS_PEDIDO) @PathVariable Long pedidoId,
            @Valid @RequestBody TraspasarReservaRequest request) {
        return ApiResponse.exitoso(reservas.traspasar(empresaId, pedidoId, request), "Reserva traspasada");
    }
}
