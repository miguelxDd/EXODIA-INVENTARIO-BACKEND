package com.exodia.inventario.interfaz.rest.ajuste;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.comando.MotivoAjusteService;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.interfaz.dto.request.ActualizarMotivoAjusteRequest;
import com.exodia.inventario.interfaz.dto.request.CrearMotivoAjusteRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.MotivoAjusteResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/motivos-ajuste")
@RequiredArgsConstructor
@Tag(name = "Motivos de ajuste", description = "Catalogo de motivos de ajuste por empresa")
public class MotivoAjusteController {

    private final MotivoAjusteService motivos;

    @RequiereAccion("inventario.parametro.gestionar")
    @PostMapping
    @Operation(summary = "Crear motivo de ajuste")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Motivo creado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Codigo repetido")
    })
    public ResponseEntity<ApiResponse<MotivoAjusteResponse>> crear(
            @EmpresaActual Long empresaId, @Valid @RequestBody CrearMotivoAjusteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(motivos.crear(empresaId, request), "Motivo creado"));
    }

    @RequiereAccion("inventario.parametro.consultar")
    @GetMapping
    @Operation(summary = "Listar motivos", description = "Activos; con incluirInactivos tambien los desactivados")
    @ApiResponses(@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Motivos"))
    public ResponseEntity<ApiResponse<List<MotivoAjusteResponse>>> listar(@EmpresaActual Long empresaId,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return ResponseEntity.ok(ApiResponse.exitoso(motivos.listar(empresaId, incluirInactivos)));
    }

    @RequiereAccion("inventario.parametro.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Obtener motivo")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Motivo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No encontrado")
    })
    public ResponseEntity<ApiResponse<MotivoAjusteResponse>> obtener(
            @EmpresaActual Long empresaId, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.exitoso(motivos.obtener(empresaId, id)));
    }

    @RequiereAccion("inventario.parametro.gestionar")
    @PatchMapping("/{id}")
    @Operation(summary = "Actualizar motivo")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Motivo actualizado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No encontrado")
    })
    public ResponseEntity<ApiResponse<MotivoAjusteResponse>> actualizar(
            @EmpresaActual Long empresaId, @PathVariable Long id,
            @Valid @RequestBody ActualizarMotivoAjusteRequest request) {
        return ResponseEntity.ok(ApiResponse.exitoso(motivos.actualizar(empresaId, id, request), "Motivo actualizado"));
    }

    @RequiereAccion("inventario.parametro.gestionar")
    @PatchMapping("/{id}/reactivar")
    @Operation(summary = "Reactivar motivo")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Reactivado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No encontrado")
    })
    public ResponseEntity<ApiResponse<MotivoAjusteResponse>> reactivar(
            @EmpresaActual Long empresaId, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.exitoso(motivos.reactivar(empresaId, id), "Motivo reactivado"));
    }

    @RequiereAccion("inventario.parametro.gestionar")
    @DeleteMapping("/{id}/desactivar")
    @Operation(summary = "Desactivar motivo", description = "Los ajustes anteriores lo conservan")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Desactivado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No encontrado")
    })
    public ResponseEntity<Void> desactivar(@EmpresaActual Long empresaId, @PathVariable Long id) {
        motivos.desactivar(empresaId, id);
        return ResponseEntity.noContent().build();
    }
}
