package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.inventario.aplicacion.comando.BodegaInicialService;
import com.exodia.inventario.interfaz.dto.request.AsegurarBodegaRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.BodegaAseguradaResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/interno/v1/aprovisionamiento")
@RequiredArgsConstructor
@Tag(name = "Aprovisionamiento de empresas")
public class AprovisionamientoInternoController {

    private final BodegaInicialService bodegas;

    @RequiereAccion("inventario.aprovisionamiento.ejecutar")
    @PutMapping("/bodega")
    @Operation(summary = "Asegurar la bodega inicial de la empresa del token")
    public ApiResponse<BodegaAseguradaResponse> bodega(@EmpresaActual Long empresaId,
                                                       @Valid @RequestBody AsegurarBodegaRequest request) {
        return ApiResponse.exitoso(bodegas.asegurar(empresaId, request));
    }
}
