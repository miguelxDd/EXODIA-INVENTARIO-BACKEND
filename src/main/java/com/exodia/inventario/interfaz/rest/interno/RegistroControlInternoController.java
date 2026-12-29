package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.comando.RespaldoService;
import com.exodia.inventario.interfaz.dto.request.AdjuntarDocumentoRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
@RequestMapping("/interno/v1/registro-control")
@RequiredArgsConstructor
public class RegistroControlInternoController {
    private final RespaldoService respaldos;

    @RequiereAccion("inventario.registro_control.adjuntar")
    @PostMapping("/documentos")
    public ApiResponse<Void> adjuntar(@EmpresaActual Long empresaId,
                                      @Valid @RequestBody AdjuntarDocumentoRequest request) {
        respaldos.adjuntar(empresaId, request);
        return ApiResponse.exitoso(null, "Documento registrado");
    }
}
