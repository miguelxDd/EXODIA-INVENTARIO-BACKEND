package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.inventario.aplicacion.comando.LiberacionInspeccionService;
import com.exodia.inventario.interfaz.dto.request.LiberarInspeccionRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.LiberacionInspeccionResponse;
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
@RequestMapping("/interno/v1/inspecciones")
@RequiredArgsConstructor
@Tag(name = "Inspección de compras")
public class InspeccionInternoController {

    private final LiberacionInspeccionService liberaciones;

    @RequiereAccion("inventario.recepcion.liberar_inspeccion")
    @PostMapping("/liberar")
    @Operation(summary = "Sacar de cuarentena lo que el acta aceptó")
    public ApiResponse<LiberacionInspeccionResponse> liberar(@EmpresaActual Long empresaId,
            @RequestHeader("Idempotency-Key") String clave, @Valid @RequestBody LiberarInspeccionRequest request) {
        return ApiResponse.exitoso(liberaciones.liberar(empresaId, clave, request));
    }
}
