package com.exodia.inventario.interfaz.rest.inventario;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.ExigeTodaLaEmpresa;
import com.exodia.inventario.aplicacion.consulta.ConciliacionService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ConciliacionResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ExigeTodaLaEmpresa
@RequestMapping("/api/v1/conciliacion")
@RequiredArgsConstructor
@Tag(name = "Conciliacion", description = "Cuadre del inventario contra sus invariantes")
public class ConciliacionController {

    private final ConciliacionService conciliacion;

    @RequiereAccion("inventario.conciliacion.consultar")
    @GetMapping
    @Operation(summary = "Cuadrar el inventario", description = "Solo lectura")
    @ApiResponses({@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Resultado")})
    public ApiResponse<ConciliacionResponse> conciliar(@EmpresaActual Long empresaId) {
        return ApiResponse.exitoso(conciliacion.conciliar(empresaId));
    }

    @RequiereAccion("inventario.conciliacion.ejecutar")
    @PostMapping("/ejecuciones")
    @Operation(summary = "Cuadrar y notificar", description = "Si hay diferencias guarda el evento en el outbox")
    @ApiResponses({@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Resultado")})
    public ApiResponse<ConciliacionResponse> ejecutar(@EmpresaActual Long empresaId) {
        return ApiResponse.exitoso(conciliacion.conciliarYRegistrar(empresaId));
    }
}
