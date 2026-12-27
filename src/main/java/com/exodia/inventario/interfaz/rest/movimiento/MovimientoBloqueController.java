package com.exodia.inventario.interfaz.rest.movimiento;

import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.MovimientoBloqueService;
import com.exodia.inventario.interfaz.dto.request.MoverEnBloqueRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.MovimientoBloqueResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/movimientos")
@RequiredArgsConstructor
@Tag(name = "Movimientos", description = "Movimientos internos de contenedores")
public class MovimientoBloqueController {

    private final ComandoUnico comandos;
    private final MovimientoBloqueService movimientos;

    @PostMapping("/lotes")
    @Operation(summary = "Mover contenedores en bloque",
            description = "Por ids, por lote o por recepcion, a una ubicacion de la misma bodega; todo o nada")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Contenedores movidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Seleccion invalida o algun contenedor no se puede mover"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion, contenedor, lote o recepcion no encontrados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Idempotency-Key reutilizada con otro cuerpo")
    })
    public ResponseEntity<ApiResponse<MovimientoBloqueResponse>> mover(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody MoverEnBloqueRequest request) {
        MovimientoBloqueResponse response = comandos.ejecutarSiHayClave(empresaId, "MOVIMIENTO_BLOQUE", clave, request,
                MovimientoBloqueResponse.class, () -> movimientos.mover(empresaId, request));
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Contenedores movidos"));
    }
}
