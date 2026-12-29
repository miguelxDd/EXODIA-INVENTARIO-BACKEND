package com.exodia.inventario.interfaz.rest.devolucion;

import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.DevolucionProveedorService;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.DespachoDevolucionRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.DevolucionDespachadaResponse;
import com.exodia.inventario.interfaz.dto.response.DevolucionPendienteResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/inventario/devoluciones-proveedor")
@RequiredArgsConstructor
@RequiereAccion("inventario.devolucion_proveedor.despachar")
@Tag(name = "Devoluciones a proveedor", description = "Salida de bodega de lo que Compras aprobó devolver")
public class DevolucionProveedorController {
    // Hasta aquí la referencia que guarda Compras («inv:» + clave) permite volver a la clave.
    private static final int CLAVE_CON_COMPRAS = 124;

    private final DevolucionProveedorService devoluciones;
    private final ComandoUnico comandos;

    @GetMapping
    @Operation(summary = "Devoluciones por despachar")
    public ApiResponse<List<DevolucionPendienteResponse>> pendientes(@EmpresaActual Long empresaId) {
        return ApiResponse.exitoso(devoluciones.pendientes(empresaId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Devolución con los contenedores de los que puede salir")
    public ApiResponse<DevolucionPendienteResponse> obtener(@EmpresaActual Long empresaId,
            @PathVariable @Positive Long id) {
        return ApiResponse.exitoso(devoluciones.obtener(empresaId, id));
    }

    @PostMapping("/{id}/despacho")
    @Operation(summary = "Despachar la devolución", description = "Descuenta el stock al costo promedio")
    public ApiResponse<DevolucionDespachadaResponse> despachar(@EmpresaActual Long empresaId,
            @PathVariable @Positive Long id, @RequestHeader("Idempotency-Key") String clave,
            @Valid @RequestBody DespachoDevolucionRequest datos) {
        if (clave.length() > CLAVE_CON_COMPRAS) {
            throw new OperacionInvalidaException("Idempotency-Key admite hasta " + CLAVE_CON_COMPRAS + " caracteres");
        }
        return ApiResponse.exitoso(comandos.ejecutar(empresaId, DevolucionProveedorService.COMANDO, clave,
                Map.of("id", id, "datos", datos), DevolucionDespachadaResponse.class,
                () -> devoluciones.despachar(empresaId, id, clave, datos)));
    }
}
