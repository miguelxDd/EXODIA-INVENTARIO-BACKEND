package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.inventario.aplicacion.comando.AjusteCostoService;
import com.exodia.inventario.interfaz.dto.request.CrearAjusteCostoRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteCostoResponse;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/interno/v1/ajustes-costo")
@RequiredArgsConstructor
@Tag(name = "Ajustes de costo de compra")
public class AjusteCostoInternoController {

    private final AjusteCostoService ajustes;

    @RequiereAccion("inventario.ajuste_costo.registrar")
    @PostMapping
    @Operation(summary = "Revalorizar según la factura del proveedor",
            description = "Capitaliza lo que sigue en existencia y devuelve el resto como variación")
    public ApiResponse<AjusteCostoResponse> registrar(@EmpresaActual Long empresaId,
            @RequestHeader("Idempotency-Key") String clave, @Valid @RequestBody CrearAjusteCostoRequest request) {
        return ApiResponse.exitoso(ajustes.registrar(empresaId, clave, request));
    }
}
