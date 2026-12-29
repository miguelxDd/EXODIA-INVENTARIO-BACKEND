package com.exodia.inventario.interfaz.rest.movimiento;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.MovimientoContenedorService;
import com.exodia.inventario.interfaz.dto.request.MoverContenedorRequest;
import com.exodia.inventario.interfaz.dto.request.OperacionContenedorRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.MovimientoContenedorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/movimientos/contenedores")
@RequiredArgsConstructor
@Tag(name = "Movimientos", description = "Movimientos internos de contenedores")
public class MovimientoContenedorController {

    private final MovimientoContenedorService movimientoContenedorService;

    @RequiereAccion("inventario.movimiento.ejecutar")
    @PostMapping("/{contenedorId}/mover")
    @Operation(summary = "Mover contenedor", description = "Mueve un contenedor a otra ubicacion dentro de la misma bodega")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Contenedor movido"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Movimiento invalido"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor o ubicacion no encontrados")
    })
    public ResponseEntity<ApiResponse<MovimientoContenedorResponse>> mover(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @PathVariable Long contenedorId,
            @Valid @RequestBody MoverContenedorRequest request) {
        MovimientoContenedorResponse response = movimientoContenedorService.mover(empresaId, contenedorId, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Contenedor movido exitosamente"));
    }

    @RequiereAccion("inventario.movimiento.ejecutar")
    @PostMapping("/{contenedorId}/enviar-standby")
    @Operation(summary = "Enviar a standby", description = "Mueve un contenedor a la ubicacion standby configurada en su bodega")
    public ResponseEntity<ApiResponse<MovimientoContenedorResponse>> enviarAStandby(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @PathVariable Long contenedorId,
            @Valid @RequestBody(required = false) OperacionContenedorRequest request) {
        OperacionContenedorRequest payload = request != null ? request : new OperacionContenedorRequest(null);
        MovimientoContenedorResponse response = movimientoContenedorService.enviarAStandby(
                empresaId, contenedorId, payload);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Contenedor enviado a standby"));
    }

    @RequiereAccion("inventario.movimiento.ejecutar")
    @PostMapping("/{contenedorId}/sacar-standby")
    @Operation(summary = "Sacar de standby", description = "Saca un contenedor desde standby hacia una ubicacion operativa")
    public ResponseEntity<ApiResponse<MovimientoContenedorResponse>> sacarDeStandby(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @PathVariable Long contenedorId,
            @Valid @RequestBody MoverContenedorRequest request) {
        MovimientoContenedorResponse response = movimientoContenedorService.sacarDeStandby(
                empresaId, contenedorId, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Contenedor retirado de standby"));
    }
}
