package com.exodia.inventario.interfaz.rest.reserva;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.interfaz.dto.request.FiltroReservaRequest;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.PageRequest;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.ReservaService;
import com.exodia.inventario.interfaz.dto.request.CrearReservaRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ReservaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reservas")
@RequiredArgsConstructor
@Tag(name = "Reservas", description = "Reservas de stock sobre contenedores")
public class ReservaController {

    private final ReservaService reservaService;

    @RequiereAccion("inventario.reserva.crear_manual")
    @PostMapping
    @Operation(summary = "Crear reserva",
            description = "Reserva manual, solo para administradores; las ventas reservan por la ruta interna")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Reserva creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "No es administrador de la empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Stock insuficiente o datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado")
    })
    public ResponseEntity<ApiResponse<ReservaResponse>> crear(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearReservaRequest request) {
        ReservaResponse response = reservaService.crear(empresaId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Reserva creada exitosamente"));
    }

    @RequiereAccion("inventario.reserva.consultar")
    @GetMapping
    @Operation(summary = "Listar reservas", description = "Paginada, por bodega, producto, estado y documento")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Pagina de reservas")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<ReservaResponse>>> buscar(
            @EmpresaActual Long empresaId,
            @ParameterObject FiltroReservaRequest filtro,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanio) {
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(reservaService.buscar(empresaId, filtro,
                PageRequest.of(Math.max(pagina, 0), Math.clamp(tamanio, 1, 200))))));
    }

    @RequiereAccion("inventario.reserva.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Obtener reserva por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Reserva encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Reserva no encontrada")
    })
    public ResponseEntity<ApiResponse<ReservaResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.RESERVA) @PathVariable Long id) {
        ReservaResponse response = reservaService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.reserva.consultar")
    @GetMapping("/contenedor/{contenedorId}")
    @Operation(summary = "Listar reservas por contenedor", description = "Reservas activas (PENDIENTE/PARCIAL) de un contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de reservas")
    })
    public ResponseEntity<ApiResponse<List<ReservaResponse>>> listarPorContenedor(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @PathVariable Long contenedorId) {
        List<ReservaResponse> response = reservaService.listarPorContenedor(empresaId, contenedorId);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.reserva.gestionar")
    @PatchMapping("/{id}/cancelar")
    @Operation(summary = "Cancelar reserva", description = "Cancela una reserva activa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Reserva cancelada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "No se puede cancelar")
    })
    public ResponseEntity<ApiResponse<ReservaResponse>> cancelar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.RESERVA) @PathVariable Long id) {
        ReservaResponse response = reservaService.cancelar(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Reserva cancelada"));
    }
}
