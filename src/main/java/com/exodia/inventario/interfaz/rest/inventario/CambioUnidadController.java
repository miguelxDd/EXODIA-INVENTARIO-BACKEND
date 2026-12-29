package com.exodia.inventario.interfaz.rest.inventario;

import com.exodia.inventario.aplicacion.comando.unidad.CambioUnidadService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.NumeroCambioUnidadResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventario/cambios-unidad")
@RequiredArgsConstructor
@Tag(name = "Cambio de unidad base", description = "Documento de Inventario de un cambio que orquesta Catálogo")
public class CambioUnidadController {

    private final CambioUnidadService cambios;

    @RequiereAccion("inventario.kardex.consultar")
    @GetMapping("/{cambioId}")
    @Operation(summary = "Número del documento de un cambio", description = "404 si Inventario no participó")
    public ApiResponse<NumeroCambioUnidadResponse> numero(@EmpresaActual Long empresaId,
                                                          @PathVariable UUID cambioId) {
        var cambio = cambios.consultar(empresaId, cambioId);
        return ApiResponse.exitoso(new NumeroCambioUnidadResponse(cambio.cambioId(), cambio.estado(), cambio.numero()));
    }
}
