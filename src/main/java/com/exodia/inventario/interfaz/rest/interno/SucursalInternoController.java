package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.consulta.UsoSucursalQueryService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.UsoSucursalResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/interno/v1/sucursales")
@RequiredArgsConstructor
@Tag(name = "Sucursales para otros servicios")
public class SucursalInternoController {

    private final UsoSucursalQueryService uso;

    @RequiereAccion("inventario.sucursal.consultar_uso")
    @GetMapping("/{id}/uso")
    @Operation(summary = "Bodegas activas de una sucursal de la empresa del token")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "Lista, vacía si no tiene bodegas activas"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
                    description = "El token no trae inventario.sucursal.consultar_uso")
    })
    public ApiResponse<UsoSucursalResponse> uso(@EmpresaActual Long empresaId, @PathVariable Long id) {
        return ApiResponse.exitoso(uso.consultar(empresaId, id));
    }
}
