package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.inventario.aplicacion.comando.MaximoMinimoService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.MaximoMinimoResponse;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/interno/v1/maximos-minimos")
@RequiredArgsConstructor
@Tag(name = "Máximos y mínimos para reposición")
public class ParametroStockInternoController {

    private final MaximoMinimoService maximosMinimos;

    @RequiereAccion("inventario.parametro.consultar")
    @GetMapping
    @Operation(summary = "Reglas de una bodega con su saldo actual")
    public ApiResponse<List<MaximoMinimoResponse>> listar(@EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam Long bodegaId) {
        return ApiResponse.exitoso(maximosMinimos.listar(empresaId, bodegaId, null, null));
    }
}
