package com.exodia.inventario.interfaz.rest.reportes;

import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.RangoEtiquetasService;
import com.exodia.inventario.interfaz.dto.request.RangoEtiquetasRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.RangoEtiquetasResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/etiquetas")
@RequiredArgsConstructor
@Tag(name = "Etiquetas", description = "Etiquetas de contenedores, ubicaciones y nodos de la estructura, en JSON, SVG, PNG y ZPL con CODE_128 o QR")
public class RangoEtiquetasController {

    private final ComandoUnico comandos;
    private final RangoEtiquetasService rangos;

    @PostMapping("/rangos")
    @Operation(summary = "Reservar codigos preimpresos",
            description = "Entrega codigos nuevos de la empresa y su ZPL; con Idempotency-Key, repetir devuelve los mismos")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Codigos reservados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Cantidad fuera de 1..500"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Idempotency-Key reutilizada con otro cuerpo")
    })
    public ResponseEntity<ApiResponse<RangoEtiquetasResponse>> reservar(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody RangoEtiquetasRequest request) {
        RangoEtiquetasResponse response = comandos.ejecutarSiHayClave(empresaId, "RANGO_ETIQUETAS", clave, request,
                RangoEtiquetasResponse.class, () -> rangos.reservar(empresaId, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Códigos reservados"));
    }
}
