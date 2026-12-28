package com.exodia.inventario.interfaz.rest.catalogo;

import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.EstructuraService;
import com.exodia.inventario.aplicacion.comando.GeneracionEstructuraService;
import com.exodia.inventario.aplicacion.consulta.EstructuraQueryService;
import com.exodia.inventario.interfaz.dto.request.ActualizarNodoRequest;
import com.exodia.inventario.interfaz.dto.request.CrearNodoRequest;
import com.exodia.inventario.interfaz.dto.request.CrearUbicacionEnNodoRequest;
import com.exodia.inventario.interfaz.dto.request.GenerarEstructuraRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.GeneracionEstructuraResponse;
import com.exodia.inventario.interfaz.dto.response.NodoArbolResponse;
import com.exodia.inventario.interfaz.dto.response.NodoDetalleResponse;
import com.exodia.inventario.interfaz.dto.response.NodoResponse;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/estructura")
@RequiredArgsConstructor
@Tag(name = "Estructura fisica", description = "Zonas, pasillos, estantes y niveles de cada bodega, con codigo propio")
public class EstructuraController {

    private final EstructuraService estructuraService;
    private final EstructuraQueryService consultaService;
    private final GeneracionEstructuraService generacionService;
    private final ComandoUnico comandos;

    @GetMapping("/bodegas/{bodegaId}/arbol")
    @Operation(summary = "Arbol de la bodega", description = "Nodos anidados por orden y codigo, con las ubicaciones directas de cada uno")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Arbol de la bodega"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada")
    })
    public ResponseEntity<ApiResponse<List<NodoArbolResponse>>> arbol(
            @EmpresaActual Long empresaId,
            @PathVariable Long bodegaId,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return ResponseEntity.ok(ApiResponse.exitoso(consultaService.arbol(empresaId, bodegaId, incluirInactivos)));
    }

    @GetMapping("/nodos/{id}")
    @Operation(summary = "Detalle de un nodo", description = "Ruta, hijos directos y resumen de ubicaciones, contenedores y cantidad bajo el nodo")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Detalle del nodo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<ApiResponse<NodoDetalleResponse>> detalle(
            @EmpresaActual Long empresaId,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.exitoso(consultaService.detalle(empresaId, id)));
    }

    @GetMapping("/nodos/{id}/ubicaciones")
    @Operation(summary = "Ubicaciones de un nodo", description = "Las que cuelgan del nodo y, con descendientes, de todo su subarbol")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Ubicaciones activas"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<ApiResponse<List<UbicacionResponse>>> ubicaciones(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "true") boolean descendientes) {
        return ResponseEntity.ok(ApiResponse.exitoso(consultaService.ubicaciones(empresaId, id, descendientes)));
    }

    @PostMapping("/nodos")
    @Operation(summary = "Crear nodo", description = "La politica de jerarquia decide que tipo puede colgar de cual; el codigo se compone desde la raiz")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Nodo creado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos o jerarquia no permitida"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega o padre no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Codigo ya usado por otro nodo, ubicacion, contenedor o documento")
    })
    public ResponseEntity<ApiResponse<NodoResponse>> crear(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearNodoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(estructuraService.crearNodo(empresaId, request), "Nodo creado exitosamente"));
    }

    @PatchMapping("/nodos/{id}")
    @Operation(summary = "Editar nodo", description = "Nombre, codigo de barras y orden; exige la version leida")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Nodo actualizado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Version desactualizada o codigo ocupado")
    })
    public ResponseEntity<ApiResponse<NodoResponse>> actualizar(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @Valid @RequestBody ActualizarNodoRequest request) {
        return ResponseEntity.ok(ApiResponse.exitoso(estructuraService.actualizarNodo(empresaId, id, request),
                "Nodo actualizado exitosamente"));
    }

    @DeleteMapping("/nodos/{id}")
    @Operation(summary = "Desactivar nodo", description = "Solo sin existencias, sin nodos hijos activos y sin ubicaciones activas")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Nodo desactivado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "El nodo tiene existencias, hijos o ubicaciones activas")
    })
    public ResponseEntity<Void> desactivar(
            @EmpresaActual Long empresaId,
            @PathVariable Long id) {
        estructuraService.desactivarNodo(empresaId, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/nodos/{id}/ubicaciones")
    @Operation(summary = "Crear ubicacion bajo un nodo", description = "Hereda del nodo zona, pasillo, estante y nivel")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Ubicacion creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Codigo ya usado")
    })
    public ResponseEntity<ApiResponse<UbicacionResponse>> crearUbicacion(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @Valid @RequestBody CrearUbicacionEnNodoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.exitoso(
                estructuraService.crearUbicacion(empresaId, id, request), "Ubicación creada exitosamente"));
    }

    @PostMapping("/bodegas/{bodegaId}/generaciones")
    @Operation(summary = "Generar estructura en masa",
            description = "Monta niveles anidados con patron de numeracion y, opcionalmente, ubicaciones. Con simular=true no crea nada ni exige Idempotency-Key; si no, la clave es obligatoria y repetirla devuelve el resultado anterior")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Simulacion"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Estructura generada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Plan invalido, tope superado o falta la clave"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega o nodo padre no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Clave usada con otros datos o codigo en conflicto")
    })
    public ResponseEntity<ApiResponse<GeneracionEstructuraResponse>> generar(
            @EmpresaActual Long empresaId,
            @PathVariable Long bodegaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody GenerarEstructuraRequest request) {
        if (Boolean.TRUE.equals(request.simular())) {
            return ResponseEntity.ok(ApiResponse.exitoso(generacionService.generar(empresaId, bodegaId, request),
                    "Simulacion de la estructura"));
        }
        GeneracionEstructuraResponse respuesta = comandos.ejecutar(empresaId, "ESTRUCTURA_GENERAR", clave,
                new Object[]{bodegaId, request}, GeneracionEstructuraResponse.class,
                () -> generacionService.generar(empresaId, bodegaId, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(respuesta, "Estructura generada"));
    }
}
