package com.exodia.inventario.interfaz.rest.catalogo;

import com.exodia.sesion.EmpresaActual;
import org.springframework.security.access.prepost.PreAuthorize;
import com.exodia.inventario.aplicacion.comando.unidad.ProyeccionConversionService;
import com.exodia.inventario.interfaz.dto.request.ActualizarProyeccionConversionRequest;
import com.exodia.inventario.repository.catalogo.ProyeccionConversionRepository;
import com.exodia.inventario.aplicacion.comando.ConversionUnidadService;
import com.exodia.inventario.interfaz.dto.request.ActualizarConversionUnidadRequest;
import com.exodia.inventario.interfaz.dto.request.CrearConversionUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.CalculoConversionResponse;
import com.exodia.inventario.interfaz.dto.response.ConversionUnidadResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/conversiones-unidad")
@RequiredArgsConstructor
@Tag(name = "Conversiones de Unidad", description = "CRUD de conversiones de unidad")
public class ConversionUnidadController {

    private final ConversionUnidadService conversionUnidadService;
    private final ProyeccionConversionService proyeccion;

    @PostMapping
    @Operation(summary = "Crear conversion de unidad")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-052: se administran en Catálogo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Conversion creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad no encontrada")
    })
    public ResponseEntity<ApiResponse<ConversionUnidadResponse>> crear(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearConversionUnidadRequest request) {
        ConversionUnidadResponse response = conversionUnidadService.crear(empresaId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Conversión de unidad creada exitosamente"));
    }

    @GetMapping("/calculo")
    @Operation(summary = "Calcular una conversion sin aplicarla",
            description = "Usa la regla del producto y, si no la hay, la general")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Resultado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No hay regla de conversion")
    })
    public ResponseEntity<ApiResponse<CalculoConversionResponse>> calcular(
            @EmpresaActual Long empresaId,
            @RequestParam Long unidadOrigenId,
            @RequestParam Long unidadDestinoId,
            @RequestParam java.math.BigDecimal cantidad,
            @RequestParam(required = false) Long productoId) {
        return ResponseEntity.ok(ApiResponse.exitoso(conversionUnidadService.calcular(
                empresaId, unidadOrigenId, unidadDestinoId, productoId, cantidad)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener conversion por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversion encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversion no encontrada")
    })
    public ResponseEntity<ApiResponse<ConversionUnidadResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @PathVariable Long id) {
        ConversionUnidadResponse response = conversionUnidadService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @PutMapping("/{id}/proyeccion")
    @PreAuthorize("hasAuthority('ROLE_catalogo')")
    @Operation(summary = "Recibir una equivalencia de Catálogo",
            description = "Crea o actualiza la conversión con el mismo id; idempotente por versión")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Proyección vigente, aunque la versión recibida se ignore"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "El id o una unidad no son de la empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-030: se desactiva una regla en uso")
    })
    public ResponseEntity<ApiResponse<Void>> proyectar(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @Valid @RequestBody ActualizarProyeccionConversionRequest r) {
        proyeccion.proyectar(empresaId, id, new ProyeccionConversionRepository.Datos(r.productoId(),
                r.unidadOrigenId(), r.unidadDestinoId(), r.factor(), r.operacion(), r.activo(), r.version()));
        return ResponseEntity.ok(ApiResponse.exitoso((Void) null));
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_inventario', 'ROLE_catalogo')")
    @Operation(summary = "Listar conversiones por empresa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de conversiones")
    })
    public ResponseEntity<ApiResponse<List<ConversionUnidadResponse>>> listarPorEmpresa(
            @EmpresaActual Long empresaId,
            @RequestParam(required = false) Long unidadOrigenId,
            @RequestParam(required = false) Long productoId,
            @RequestParam(defaultValue = "false") boolean incluirInactivas) {
        List<ConversionUnidadResponse> response = conversionUnidadService
                .listarPorEmpresa(empresaId, incluirInactivas).stream()
                .filter(c -> unidadOrigenId == null || unidadOrigenId.equals(c.unidadOrigenId()))
                .filter(c -> productoId == null || productoId.equals(c.productoId()))
                .toList();
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Actualizar conversion de unidad")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-052: se administran en Catálogo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversion actualizada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversion no encontrada")
    })
    public ResponseEntity<ApiResponse<ConversionUnidadResponse>> actualizar(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @Valid @RequestBody ActualizarConversionUnidadRequest request) {
        ConversionUnidadResponse response = conversionUnidadService.actualizar(empresaId, id, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Conversión actualizada exitosamente"));
    }

    @DeleteMapping("/{id}/desactivar")
    @Operation(summary = "Desactivar conversion", description = "Soft delete de la conversion de unidad")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Conversion desactivada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-030: esta en uso; INV-052: se administran en Catálogo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversion no encontrada")
    })
    public ResponseEntity<Void> desactivar(
            @EmpresaActual Long empresaId,
            @PathVariable Long id) {
        conversionUnidadService.desactivar(empresaId, id);
        return ResponseEntity.noContent().build();
    }
}
