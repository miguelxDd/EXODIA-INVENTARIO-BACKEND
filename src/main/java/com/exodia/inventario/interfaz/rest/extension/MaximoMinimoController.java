package com.exodia.inventario.interfaz.rest.extension;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.MaximoMinimoService;
import com.exodia.inventario.aplicacion.comando.RecalculoMaximoMinimo;
import com.exodia.inventario.domain.enums.EstadoStock;
import com.exodia.inventario.interfaz.dto.response.ResumenMaximoMinimoResponse;
import com.exodia.inventario.interfaz.dto.request.ActualizarMaximoMinimoRequest;
import com.exodia.inventario.interfaz.dto.request.CrearMaximoMinimoRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.MaximoMinimoResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/maximos-minimos")
@RequiredArgsConstructor
@Tag(name = "Maximos y Minimos", description = "Configuracion de stock maximo y minimo por producto-bodega")
public class MaximoMinimoController {

    private final MaximoMinimoService maximoMinimoService;
    private final RecalculoMaximoMinimo recalculo;

    @RequiereAccion("inventario.parametro.gestionar")
    @PostMapping
    @Operation(summary = "Crear configuracion", description = "Crea regla de maximo/minimo para producto-bodega")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Configuracion creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos o ya existe"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Entidad no encontrada")
    })
    public ResponseEntity<ApiResponse<MaximoMinimoResponse>> crear(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearMaximoMinimoRequest request) {
        MaximoMinimoResponse response = maximoMinimoService.crear(empresaId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Configuración de max/min creada"));
    }

    @RequiereAccion("inventario.parametro.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Obtener configuracion por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuracion encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No encontrada")
    })
    public ResponseEntity<ApiResponse<MaximoMinimoResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.MAXIMO_MINIMO) @PathVariable Long id) {
        MaximoMinimoResponse response = maximoMinimoService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.parametro.consultar")
    @GetMapping
    @Operation(summary = "Listar configuraciones", description = "Todas las de la empresa, con filtros por bodega, producto y estado; el saldo se calcula al momento")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de configuraciones"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Estado no valido")
    })
    public ResponseEntity<ApiResponse<List<MaximoMinimoResponse>>> listar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) EstadoStock estado) {
        return ResponseEntity.ok(ApiResponse.exitoso(
                maximoMinimoService.listar(empresaId, bodegaId, productoId, estado)));
    }

    @RequiereAccion("inventario.parametro.consultar")
    @GetMapping("/resumen")
    @Operation(summary = "Conteo por estado", description = "Cuantas configuraciones estan debajo, en rango y arriba")
    @ApiResponses(@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conteos"))
    public ResponseEntity<ApiResponse<ResumenMaximoMinimoResponse>> resumen(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId) {
        return ResponseEntity.ok(ApiResponse.exitoso(ResumenMaximoMinimoResponse.de(
                maximoMinimoService.listar(empresaId, bodegaId, null, null))));
    }

    @RequiereAccion("inventario.parametro.gestionar")
    @PostMapping("/recalculo")
    @Operation(summary = "Releer el stock ahora", description = "Guarda la verificacion de las configuraciones filtradas y avisa las que acaban de quedar debajo del minimo; repetirlo no repite avisos")
    @ApiResponses(@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuraciones verificadas"))
    public ResponseEntity<ApiResponse<List<MaximoMinimoResponse>>> recalcular(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long productoId) {
        recalculo.recalcular(empresaId, bodegaId, productoId);
        return ResponseEntity.ok(ApiResponse.exitoso(
                maximoMinimoService.listar(empresaId, bodegaId, productoId, null), "Stock releido"));
    }

    @RequiereAccion("inventario.parametro.gestionar")
    @PatchMapping("/{id}")
    @Operation(summary = "Actualizar configuracion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuracion actualizada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No encontrada")
    })
    public ResponseEntity<ApiResponse<MaximoMinimoResponse>> actualizar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.MAXIMO_MINIMO) @PathVariable Long id,
            @Valid @RequestBody ActualizarMaximoMinimoRequest request) {
        MaximoMinimoResponse response = maximoMinimoService.actualizar(empresaId, id, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Configuración actualizada"));
    }

    @RequiereAccion("inventario.parametro.gestionar")
    @DeleteMapping("/{id}/desactivar")
    @Operation(summary = "Desactivar configuracion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Configuracion desactivada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No encontrada")
    })
    public ResponseEntity<Void> desactivar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.MAXIMO_MINIMO) @PathVariable Long id) {
        maximoMinimoService.desactivar(empresaId, id);
        return ResponseEntity.noContent().build();
    }
}
