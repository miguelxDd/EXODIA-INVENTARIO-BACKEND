package com.exodia.inventario.interfaz.rest.extension;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.ConfiguracionProductoService;
import com.exodia.inventario.interfaz.dto.request.ActualizarConfiguracionProductoRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ConfiguracionProductoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/v1/configuracion-producto")
@RequiredArgsConstructor
@Tag(name = "Configuracion Producto", description = "Parametros por producto por empresa")
public class ConfiguracionProductoController {

    private final ConfiguracionProductoService configuracionProductoService;

    @RequiereAccion("inventario.parametro.consultar")
    @GetMapping("/{productoId}")
    @Operation(summary = "Obtener configuracion por producto", description = "Obtiene o crea configuracion con defaults para un producto")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuracion obtenida")
    })
    public ResponseEntity<ApiResponse<ConfiguracionProductoResponse>> obtenerPorProducto(
            @EmpresaActual Long empresaId,
            @PathVariable Long productoId) {
        ConfiguracionProductoResponse response = configuracionProductoService.obtenerOCrear(empresaId, productoId);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.parametro.gestionar")
    @PatchMapping("/{productoId}")
    @Operation(summary = "Actualizar configuracion de producto")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuracion actualizada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No encontrada")
    })
    public ResponseEntity<ApiResponse<ConfiguracionProductoResponse>> actualizar(
            @EmpresaActual Long empresaId,
            @PathVariable Long productoId,
            @Valid @RequestBody ActualizarConfiguracionProductoRequest request) {
        ConfiguracionProductoResponse response = configuracionProductoService.actualizar(
                empresaId, productoId, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Configuración actualizada"));
    }
}
