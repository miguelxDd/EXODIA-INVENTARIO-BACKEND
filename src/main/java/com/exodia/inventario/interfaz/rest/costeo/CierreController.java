package com.exodia.inventario.interfaz.rest.costeo;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.ExigeTodaLaEmpresa;
import com.exodia.inventario.aplicacion.comando.CierreInventarioService;
import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.interfaz.dto.request.CrearCierreRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.CierreResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@ExigeTodaLaEmpresa
@RequestMapping("/api/v1/cierres")
@RequiredArgsConstructor
@Tag(name = "Cierres", description = "Cierre de inventario del ejercicio ligado al conteo fisico")
public class CierreController {

    private final CierreInventarioService cierres;
    private final ComandoUnico comandos;

    @RequiereAccion("inventario.cierre.crear")
    @PostMapping
    @Operation(summary = "Cerrar el ejercicio", description = "Uno por ejercicio. Exige Idempotency-Key.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Cierre creado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Faltan contenedores o justificaciones"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conteo de otra empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Ejercicio o conteo ya cerrado")
    })
    public ResponseEntity<ApiResponse<CierreResponse>> crear(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody CrearCierreRequest request) {
        CierreResponse cierre = comandos.ejecutar(empresaId, "CIERRE", clave, request, CierreResponse.class,
                () -> cierres.crear(empresaId, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.exitoso(cierre, "Cierre registrado"));
    }

    @RequiereAccion("inventario.cierre.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Cierre con sus lineas")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Cierre"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No existe en la empresa")
    })
    public ApiResponse<CierreResponse> obtener(@EmpresaActual Long empresaId, @PathVariable Long id) {
        return ApiResponse.exitoso(cierres.obtener(empresaId, id));
    }

    @RequiereAccion("inventario.cierre.consultar")
    @GetMapping
    @Operation(summary = "Cierres de la empresa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Cierres sin lineas")
    })
    public ApiResponse<List<CierreResponse>> listar(@EmpresaActual Long empresaId) {
        return ApiResponse.exitoso(cierres.listar(empresaId));
    }
}
