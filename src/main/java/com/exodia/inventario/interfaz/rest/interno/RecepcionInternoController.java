package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.RecepcionService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ResolucionRecepcionResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/interno/v1/recepciones")
@RequiredArgsConstructor
@Tag(name = "Recepciones para otros servicios")
public class RecepcionInternoController {

    private final ComandoUnico comandos;

    @RequiereAccion("inventario.recepcion.resolver")
    @PostMapping("/por-referencia/{referencia}/resolver")
    @Operation(summary = "Confirmar o descartar la recepción que Compras anotó",
            description = "CONFIRMADA si ya se registró; si no, DESCARTADA y su clave no se podrá ejecutar")
    public ApiResponse<ResolucionRecepcionResponse> resolver(@EmpresaActual Long empresaId,
            @PathVariable @Pattern(regexp = "inv:[A-Za-z0-9._:-]{1,124}") String referencia) {
        boolean descartada = comandos.descartar(empresaId, RecepcionService.COMANDO, referencia.substring(4));
        return ApiResponse.exitoso(new ResolucionRecepcionResponse(descartada ? "DESCARTADA" : "CONFIRMADA"));
    }
}
