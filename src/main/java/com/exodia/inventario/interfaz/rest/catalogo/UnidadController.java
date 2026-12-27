package com.exodia.inventario.interfaz.rest.catalogo;

import com.exodia.sesion.EmpresaActual;
import org.springframework.security.access.prepost.PreAuthorize;
import com.exodia.inventario.aplicacion.comando.UnidadService;
import com.exodia.inventario.aplicacion.comando.unidad.ProyeccionUnidadService;
import com.exodia.inventario.domain.vo.DatosUnidad;
import com.exodia.inventario.domain.vo.MedidaUnidad;
import com.exodia.inventario.interfaz.dto.request.ActualizarProyeccionUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.UsoUnidadResponse;
import com.exodia.inventario.interfaz.mapper.UnidadMapper;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.exodia.inventario.interfaz.dto.request.ActualizarUnidadRequest;
import com.exodia.inventario.interfaz.dto.request.CrearUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.UnidadResponse;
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
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/unidades")
@RequiredArgsConstructor
@Tag(name = "Unidades", description = "CRUD de unidades de medida")
public class UnidadController {

    private final UnidadService unidadService;
    private final ProyeccionUnidadService proyeccionUnidadService;
    private final UnidadMapper unidadMapper;

    @PostMapping
    @Operation(summary = "Crear unidad de medida")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-034: las unidades se administran en Catálogo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Unidad creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Empresa no encontrada")
    })
    public ResponseEntity<ApiResponse<UnidadResponse>> crear(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearUnidadRequest request) {
        UnidadResponse response = unidadService.crear(empresaId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Unidad creada exitosamente"));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_inventario', 'ROLE_ventas', 'ROLE_catalogo')")
    @Operation(summary = "Obtener unidad por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Unidad encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad no encontrada")
    })
    public ResponseEntity<ApiResponse<UnidadResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @PathVariable Long id) {
        UnidadResponse response = unidadService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_inventario', 'ROLE_catalogo')")
    @Operation(summary = "Listar unidades por empresa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de unidades")
    })
    public ResponseEntity<ApiResponse<List<UnidadResponse>>> listarPorEmpresa(
            @EmpresaActual Long empresaId,
            @RequestParam(defaultValue = "false") boolean incluirInactivas) {
        List<UnidadResponse> response = unidadService.listarPorEmpresa(empresaId, incluirInactivas);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @PutMapping("/{id}/proyeccion")
    @PreAuthorize("hasAuthority('ROLE_catalogo')")
    @Operation(summary = "Recibir una unidad de Catálogo",
            description = "Crea o actualiza la unidad con el mismo id; idempotente por versión")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Proyección vigente, aunque la versión recibida se ignore"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos o magnitud y factor incoherentes"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "El id pertenece a otra empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Código repetido en la empresa")
    })
    public ResponseEntity<ApiResponse<UnidadResponse>> proyectar(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @Valid @RequestBody ActualizarProyeccionUnidadRequest r) {
        var datos = new DatosUnidad(r.codigo(), r.nombre(), r.abreviatura(),
                new MedidaUnidad(r.magnitud(), r.factorReferencia()), r.decimales(), r.activo(), r.version(),
                r.codigoMh());
        return ResponseEntity.ok(ApiResponse.exitoso(
                unidadMapper.toResponse(proyeccionUnidadService.proyectar(empresaId, id, datos))));
    }

    @GetMapping("/{id}/uso")
    @PreAuthorize("hasAnyAuthority('ROLE_inventario', 'ROLE_catalogo')")
    @Operation(summary = "Consultar lo que impide desactivar una unidad")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Usos de la unidad"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad no encontrada")
    })
    public ResponseEntity<ApiResponse<UsoUnidadResponse>> uso(
            @EmpresaActual Long empresaId,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.exitoso(unidadService.uso(empresaId, id)));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Actualizar unidad")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-034: las unidades se administran en Catálogo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Unidad actualizada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad no encontrada")
    })
    public ResponseEntity<ApiResponse<UnidadResponse>> actualizar(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @Valid @RequestBody ActualizarUnidadRequest request) {
        UnidadResponse response = unidadService.actualizar(empresaId, id, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Unidad actualizada exitosamente"));
    }

    @DeleteMapping("/{id}/desactivar")
    @Operation(summary = "Desactivar unidad", description = "Soft delete de la unidad")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Unidad desactivada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-030: esta en uso; INV-034: las unidades se administran en Catálogo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad no encontrada")
    })
    public ResponseEntity<Void> desactivar(
            @EmpresaActual Long empresaId,
            @PathVariable Long id) {
        unidadService.desactivar(empresaId, id);
        return ResponseEntity.noContent().build();
    }
}
