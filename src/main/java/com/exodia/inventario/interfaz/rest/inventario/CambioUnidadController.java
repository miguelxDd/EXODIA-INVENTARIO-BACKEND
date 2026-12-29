package com.exodia.inventario.interfaz.rest.inventario;

import com.exodia.inventario.aplicacion.acceso.ExigeTodaLaEmpresa;
import com.exodia.inventario.aplicacion.comando.unidad.CambioUnidadService;
import com.exodia.inventario.interfaz.dto.request.CrearCambioUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.CambioUnidadResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@ExigeTodaLaEmpresa
@PreAuthorize("hasAuthority('ROLE_inventario') and hasAuthority('ADMIN_EMPRESA')")
@RequestMapping("/api/v1/inventario/cambios-unidad")
@RequiredArgsConstructor
@Tag(name = "Cambio de unidad base", description = "Participación de Inventario en el cambio que orquesta Catálogo")
public class CambioUnidadController {

    private final CambioUnidadService cambios;

    @PostMapping("/simulacion")
    @Operation(summary = "Simular el cambio", description = "Vista previa y bloqueos sin tocar el producto")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Vista previa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Sin permiso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad ajena")
    })
    public ResponseEntity<ApiResponse<CambioUnidadResponse>> simular(
            @EmpresaActual Long empresaId, @Valid @RequestBody CrearCambioUnidadRequest request) {
        return ResponseEntity.ok(ApiResponse.exitoso(cambios.simular(empresaId, request)));
    }

    @PutMapping("/{cambioId}")
    @Operation(summary = "Preparar el cambio",
            description = "Retiene el producto y revalida; con bloqueos responde RECHAZADO sin retener nada")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "BLOQUEADO o RECHAZADO"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad ajena"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Mismo id con otros datos")
    })
    public ResponseEntity<ApiResponse<CambioUnidadResponse>> preparar(
            @EmpresaActual Long empresaId, @PathVariable UUID cambioId,
            @Valid @RequestBody CrearCambioUnidadRequest request) {
        return ResponseEntity.ok(ApiResponse.exitoso(cambios.preparar(empresaId, cambioId, request)));
    }

    @PostMapping("/{cambioId}/aplicar")
    @Operation(summary = "Aplicar el cambio", description = "Convierte en una transacción; repetir devuelve lo mismo")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "APLICADO"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Cambio inexistente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Liberado o bloqueado")
    })
    public ResponseEntity<ApiResponse<CambioUnidadResponse>> aplicar(
            @EmpresaActual Long empresaId, @PathVariable UUID cambioId) {
        return ResponseEntity.ok(ApiResponse.exitoso(cambios.aplicar(empresaId, cambioId)));
    }

    @PostMapping("/{cambioId}/finalizar")
    @Operation(summary = "Finalizar el cambio", description = "Libera el producto de un cambio aplicado")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "FINALIZADO"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Cambio inexistente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "No está aplicado")
    })
    public ResponseEntity<ApiResponse<CambioUnidadResponse>> finalizar(
            @EmpresaActual Long empresaId, @PathVariable UUID cambioId) {
        return ResponseEntity.ok(ApiResponse.exitoso(cambios.finalizar(empresaId, cambioId)));
    }

    @DeleteMapping("/{cambioId}")
    @Operation(summary = "Cancelar el cambio", description = "Libera el producto si el cambio no se aplicó")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "LIBERADO"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "No existía"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Ya se aplicó")
    })
    public ResponseEntity<ApiResponse<CambioUnidadResponse>> liberar(
            @EmpresaActual Long empresaId, @PathVariable UUID cambioId) {
        return cambios.liberar(empresaId, cambioId)
                .map(r -> ResponseEntity.ok(ApiResponse.exitoso(r)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/{cambioId}")
    @Operation(summary = "Consultar el cambio", description = "Se usa cuando se perdió una respuesta")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Estado y resumen"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nunca llegó")
    })
    public ResponseEntity<ApiResponse<CambioUnidadResponse>> consultar(
            @EmpresaActual Long empresaId, @PathVariable UUID cambioId) {
        return ResponseEntity.ok(ApiResponse.exitoso(cambios.consultar(empresaId, cambioId)));
    }
}
