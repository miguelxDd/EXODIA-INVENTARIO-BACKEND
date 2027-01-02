package com.exodia.inventario.interfaz.rest.inventario;

import com.exodia.inventario.aplicacion.comando.consignacion.DevolucionConsignacionService;
import com.exodia.inventario.interfaz.dto.request.DevolverConsignacionRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.DevolucionConsignacionResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventario/consignaciones")
@RequiredArgsConstructor
@Tag(name = "Consignación")
public class ConsignacionController {

    private final DevolucionConsignacionService devoluciones;

    @RequiereAccion("inventario.consignacion.devolver")
    @PostMapping("/devoluciones")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Devolver al proveedor lo consignado que no se vendió")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Devuelto"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos o mercadería de otro"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor inexistente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Clave reutilizada con otros datos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Sin existencia disponible")})
    public ApiResponse<DevolucionConsignacionResponse> devolver(@EmpresaActual Long empresaId,
            @RequestHeader("Idempotency-Key") String clave, @Valid @RequestBody DevolverConsignacionRequest request) {
        return ApiResponse.exitoso(devoluciones.devolver(empresaId, clave, request));
    }
}
