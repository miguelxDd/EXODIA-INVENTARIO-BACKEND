package com.exodia.inventario.interfaz.rest.catalogo;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.interfaz.rest.acceso.FuenteInterna;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.BodegaService;
import com.exodia.inventario.interfaz.dto.request.ActualizarBodegaRequest;
import com.exodia.inventario.interfaz.dto.request.CrearBodegaRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.BodegaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Bodegas", description = "CRUD de bodegas")
public class BodegaController {

    private static final String RUTA = "/api/v1/bodegas";

    private final BodegaService bodegaService;

    @RequiereAccion("inventario.bodega.gestionar")
    @PostMapping(RUTA)
    @Operation(summary = "Crear bodega", description = "Crea una nueva bodega para la empresa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Bodega creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422",
                    description = "INV-SUC-001: la sucursal no está activa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
                    description = "INV-SUC-003: no se puede consultar la sucursal"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Empresa no encontrada")
    })
    public ResponseEntity<ApiResponse<BodegaResponse>> crear(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearBodegaRequest request) {
        BodegaResponse response = bodegaService.crear(empresaId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Bodega creada exitosamente"));
    }

    @RequiereAccion("inventario.bodega.consultar")
    @GetMapping(RUTA + "/{id}")
    @Operation(summary = "Obtener bodega por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Bodega encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada")
    })
    public ResponseEntity<ApiResponse<BodegaResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @PathVariable Long id) {
        BodegaResponse response = bodegaService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.bodega.consultar")
    @FuenteInterna
    @GetMapping({RUTA, "/interno/v1/bodegas"})
    @Operation(summary = "Listar bodegas por empresa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de bodegas"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
                    description = "INV-SUC-003: no se puede filtrar sin las sucursales")
    })
    public ResponseEntity<ApiResponse<List<BodegaResponse>>> listarPorEmpresa(
            @EmpresaActual Long empresaId,
            @Parameter(description = "La casa matriz incluye las bodegas sin asignar")
            @RequestParam(required = false) Long sucursalId) {
        List<BodegaResponse> response = bodegaService.listarPorEmpresa(empresaId, sucursalId);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.bodega.gestionar")
    @PatchMapping(RUTA + "/{id}")
    @Operation(summary = "Actualizar bodega")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Bodega actualizada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                    description = "INV-SUC-002: cambiar la sucursal de una bodega con uso es un traslado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422",
                    description = "INV-SUC-001: la sucursal no está activa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
                    description = "INV-SUC-003: no se puede consultar la sucursal"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada")
    })
    public ResponseEntity<ApiResponse<BodegaResponse>> actualizar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @PathVariable Long id,
            @Valid @RequestBody ActualizarBodegaRequest request) {
        BodegaResponse response = bodegaService.actualizar(empresaId, id, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Bodega actualizada exitosamente"));
    }

    @RequiereAccion("inventario.bodega.gestionar")
    @DeleteMapping(RUTA + "/{id}/desactivar")
    @Operation(summary = "Desactivar bodega", description = "Soft delete de la bodega")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Bodega desactivada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-030: esta en uso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada")
    })
    public ResponseEntity<Void> desactivar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @PathVariable Long id) {
        bodegaService.desactivar(empresaId, id);
        return ResponseEntity.noContent().build();
    }
}
