package com.exodia.inventario.interfaz.rest.almacen;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.comando.ConfiguracionAlmacenService;
import com.exodia.inventario.interfaz.dto.request.ActualizarConfigAlmacenRequest;
import com.exodia.inventario.interfaz.dto.request.ActualizarUbicacionesDefectoRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ConfigAlmacenResponse;
import com.exodia.inventario.interfaz.dto.response.UbicacionesDefectoResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/config-almacen")
@RequiredArgsConstructor
@Tag(name = "Configuracion de almacen", description = "Tipos de zona y de ubicacion, sus nombres y las ubicaciones por defecto")
public class ConfiguracionAlmacenController {

    private final ConfiguracionAlmacenService configuracion;

    @RequiereAccion("inventario.parametro.consultar")
    @GetMapping
    @Operation(summary = "Leer la configuracion", description = "Todos los tipos con su efecto, nombre propio y estado")
    @ApiResponses(@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuracion"))
    public ApiResponse<ConfigAlmacenResponse> obtener(@EmpresaActual Long empresaId) {
        return ApiResponse.exitoso(configuracion.obtener(empresaId));
    }

    @RequiereAccion("inventario.parametro.gestionar")
    @PutMapping
    @Operation(summary = "Actualizar la configuracion", description = "Solo cambia lo que se envia")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuracion actualizada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Tipo desconocido"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Version vieja (INV-008) o tipo que no se puede desactivar (INV-042)")
    })
    public ApiResponse<ConfigAlmacenResponse> actualizar(@EmpresaActual Long empresaId,
                                                         @Valid @RequestBody ActualizarConfigAlmacenRequest request) {
        return ApiResponse.exitoso(configuracion.actualizar(empresaId, request), "Configuración actualizada");
    }

    @RequiereAccion("inventario.parametro.consultar")
    @GetMapping("/bodegas/{bodegaId}/ubicaciones-defecto")
    @Operation(summary = "Ubicaciones por defecto de una bodega")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Elegidas y efectivas"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada")
    })
    public ApiResponse<UbicacionesDefectoResponse> defectos(@EmpresaActual Long empresaId,
                                                            @EnAlcance(RecursoBodega.BODEGA) @PathVariable Long bodegaId) {
        return ApiResponse.exitoso(configuracion.defectos(empresaId, bodegaId));
    }

    @RequiereAccion("inventario.parametro.gestionar")
    @PutMapping("/bodegas/{bodegaId}/ubicaciones-defecto")
    @Operation(summary = "Elegir las ubicaciones por defecto", description = "Reemplaza las cuatro")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Guardadas"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "La ubicacion no sirve para ese proposito"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega o ubicacion no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Version vieja (INV-008)")
    })
    public ApiResponse<UbicacionesDefectoResponse> actualizarDefectos(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @PathVariable Long bodegaId,
            @Valid @RequestBody ActualizarUbicacionesDefectoRequest request) {
        return ApiResponse.exitoso(configuracion.actualizarDefectos(empresaId, bodegaId, request),
                "Ubicaciones por defecto guardadas");
    }
}
