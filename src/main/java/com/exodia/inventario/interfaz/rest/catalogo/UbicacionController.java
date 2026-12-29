package com.exodia.inventario.interfaz.rest.catalogo;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.interfaz.rest.acceso.FuenteInterna;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import com.exodia.inventario.aplicacion.consulta.BusquedaUbicacionService;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.interfaz.dto.response.VistaPreviaUbicacionResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.UbicacionService;
import com.exodia.inventario.interfaz.dto.request.ActualizarUbicacionRequest;
import com.exodia.inventario.interfaz.dto.request.CrearUbicacionRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Ubicaciones", description = "CRUD de ubicaciones")
public class UbicacionController {

    private static final String RUTA = "/api/v1/ubicaciones";

    private final UbicacionService ubicacionService;
    private final BusquedaUbicacionService busqueda;

    @RequiereAccion("inventario.ubicacion.gestionar")
    @PostMapping(RUTA)
    @Operation(summary = "Crear ubicacion", description = "Crea una nueva ubicacion en una bodega")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Ubicacion creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada")
    })
    public ResponseEntity<ApiResponse<UbicacionResponse>> crear(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearUbicacionRequest request) {
        UbicacionResponse response = ubicacionService.crear(empresaId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Ubicación creada exitosamente"));
    }

    @RequiereAccion("inventario.ubicacion.gestionar")
    @PostMapping(RUTA + "/vista-previa")
    @Operation(summary = "Vista previa de una ubicacion",
            description = "Codigo sugerido, codigo de barras y nodos que crearia, sin guardar nada")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Vista previa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Falta el codigo o el nodo y la posicion"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega o nodo no encontrado")
    })
    public ResponseEntity<ApiResponse<VistaPreviaUbicacionResponse>> vistaPrevia(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearUbicacionRequest request) {
        return ResponseEntity.ok(ApiResponse.exitoso(ubicacionService.vistaPrevia(empresaId, request)));
    }

    @RequiereAccion("inventario.ubicacion.consultar")
    @GetMapping(RUTA + "/buscar")
    @Operation(summary = "Buscar ubicaciones",
            description = "Paginada, por codigo, nombre, codigo de barras, ruta o nodo, tipo y zona")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Pagina de ubicaciones")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<UbicacionResponse>>> buscar(
            @EmpresaActual Long empresaId,
            @RequestParam(required = false) String texto,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) TipoUbicacion tipoUbicacion,
            @RequestParam(required = false) TipoZona tipoZona,
            @PageableDefault(size = 20, sort = "codigo") Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(
                busqueda.buscar(empresaId, texto, bodegaId, tipoUbicacion, tipoZona, pageable))));
    }

    @RequiereAccion("inventario.ubicacion.consultar")
    @GetMapping(RUTA + "/{id}")
    @Operation(summary = "Obtener ubicacion por ID",
            description = "Tambien desactivada o de una bodega desactivada, para nombrar documentos antiguos")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Ubicacion encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrada")
    })
    public ResponseEntity<ApiResponse<UbicacionResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.UBICACION) @PathVariable Long id) {
        UbicacionResponse response = ubicacionService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.ubicacion.consultar")
    @FuenteInterna
    @GetMapping({RUTA, "/interno/v1/ubicaciones"})
    @Operation(summary = "Listar ubicaciones por bodega",
            description = "Activas, aunque la bodega este desactivada; con incluirInactivas tambien las desactivadas")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de ubicaciones"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada")
    })
    public ResponseEntity<ApiResponse<List<UbicacionResponse>>> listarPorBodega(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam Long bodegaId,
            @RequestParam(defaultValue = "false") boolean incluirInactivas) {
        List<UbicacionResponse> response = ubicacionService.listarPorBodega(empresaId, bodegaId, incluirInactivas);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.ubicacion.gestionar")
    @PatchMapping(RUTA + "/{id}")
    @Operation(summary = "Actualizar ubicacion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Ubicacion actualizada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrada")
    })
    public ResponseEntity<ApiResponse<UbicacionResponse>> actualizar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.UBICACION) @PathVariable Long id,
            @Valid @RequestBody ActualizarUbicacionRequest request) {
        UbicacionResponse response = ubicacionService.actualizar(empresaId, id, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Ubicación actualizada exitosamente"));
    }

    @RequiereAccion("inventario.ubicacion.gestionar")
    @DeleteMapping(RUTA + "/{id}/desactivar")
    @Operation(summary = "Desactivar ubicacion", description = "Soft delete de la ubicacion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Ubicacion desactivada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-030: esta en uso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrada")
    })
    public ResponseEntity<Void> desactivar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.UBICACION) @PathVariable Long id) {
        ubicacionService.desactivar(empresaId, id);
        return ResponseEntity.noContent().build();
    }
}
