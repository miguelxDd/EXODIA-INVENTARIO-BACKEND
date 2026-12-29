package com.exodia.inventario.interfaz.rest.catalogo;

import com.exodia.sesion.autorizacion.AccesoAutenticado;
import com.exodia.sesion.autorizacion.Autorizacion;
import com.exodia.inventario.aplicacion.consulta.BodegaOpcionesQueryService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.BodegaOpcionResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inventario/bodegas")
@RequiredArgsConstructor
@Tag(name = "Bodegas", description = "Bodegas de la empresa")
public class BodegaOpcionesController {

    private final BodegaOpcionesQueryService opciones;
    private final Autorizacion autorizacion;

    @GetMapping("/opciones")
    @AccesoAutenticado
    @Operation(summary = "Bodegas dentro del alcance del usuario",
            description = "Para selectores. destinoTraslado=true entrega todas las activas como destino de una "
                    + "transferencia y exige preparar traslados; paraAlcance=true entrega todas, sin la "
                    + "sucursal activa, para el editor de alcance, y exige alcance sobre toda la empresa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Opciones"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
                    description = "destinoTraslado sin el permiso de preparar traslados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "paraAlcance sin alcance sobre toda la empresa")
    })
    public ApiResponse<List<BodegaOpcionResponse>> opciones(
            @EmpresaActual Long empresaId,
            @RequestParam(defaultValue = "false") boolean destinoTraslado,
            @RequestParam(defaultValue = "false") boolean paraAlcance) {
        if (destinoTraslado) autorizacion.exigir("inventario.transferencia.crear");
        return ApiResponse.exitoso(opciones.opciones(empresaId, destinoTraslado, paraAlcance));
    }
}
