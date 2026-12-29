package com.exodia.inventario.interfaz.rest.costeo;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.comando.RespaldoService;
import com.exodia.inventario.interfaz.dto.request.AdjuntarDocumentoRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/registro-control")
@RequiredArgsConstructor
@Tag(name = "Registro de control", description = "Documentos de respaldo de los movimientos")
public class RegistroControlController {

    private final RespaldoService respaldos;

    @RequiereAccion("inventario.registro_control.adjuntar")
    @PostMapping("/documentos")
    @Operation(summary = "Adjuntar el documento de un movimiento",
            description = "Una sola vez por movimiento; repetir lo mismo no cambia nada")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Documento registrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Sin movimientos en la empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Ya tiene otro documento")
    })
    public ApiResponse<Void> adjuntar(@EmpresaActual Long empresaId,
                                      @Valid @RequestBody AdjuntarDocumentoRequest request) {
        respaldos.adjuntar(empresaId, request);
        return ApiResponse.exitoso(null, "Documento registrado");
    }
}
