package com.exodia.inventario.interfaz.rest.ajuste;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import org.springdoc.core.annotations.ParameterObject;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import org.springframework.web.bind.annotation.RequestHeader;
import com.exodia.inventario.aplicacion.comando.AjusteInventarioService;
import com.exodia.inventario.aplicacion.comando.ResolucionAjusteService;
import com.exodia.inventario.interfaz.dto.request.AprobarAjusteRequest;
import com.exodia.inventario.interfaz.dto.request.RechazarAjusteRequest;
import org.springframework.web.bind.annotation.PatchMapping;
import com.exodia.inventario.interfaz.dto.request.CrearAjusteRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.exodia.inventario.util.InventarioConstantes.MAX_RESULTADOS_PAGINA;
import static com.exodia.inventario.util.InventarioConstantes.TAMANIO_PAGINA_DEFAULT;

@RestController
@RequestMapping("/api/v1/ajustes")
@RequiredArgsConstructor
@Tag(name = "Ajustes", description = "Ajustes de inventario (cantidad y/o precio)")
public class AjusteController {

    private final ComandoUnico comandos;
    private final AjusteInventarioService ajusteInventarioService;
    private final ResolucionAjusteService resolucion;

    @RequiereAccion("inventario.ajuste.crear")
    @PostMapping
    @Operation(summary = "Crear ajuste", description = "Crea un ajuste con validacion de stock. Si la empresa exige aprobacion queda PENDIENTE y no mueve stock")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Ajuste creado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Idempotency-Key reutilizada con otro cuerpo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Entidad no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422",
                    description = "Stock insuficiente o contenedor de otra bodega")
    })
    public ResponseEntity<ApiResponse<AjusteResponse>> crear(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody CrearAjusteRequest request) {
        AjusteResponse response = comandos.ejecutarSiHayClave(empresaId, "AJUSTE", clave, request,
                AjusteResponse.class, () -> ajusteInventarioService.crear(empresaId, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Ajuste creado exitosamente"));
    }

    @RequiereAccion("inventario.ajuste.aprobar")
    @PatchMapping("/{id}/aprobar")
    @Operation(summary = "Aprobar un ajuste pendiente",
            description = "Aplica en el kardex la diferencia pedida. No puede aprobarlo quien lo pidió")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Ajuste aplicado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Falta la versión"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ajuste no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                    description = "No está pendiente, es propio, cambió de versión o ya no hay stock")
    })
    public ResponseEntity<ApiResponse<AjusteResponse>> aprobar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.AJUSTE) @PathVariable Long id,
            @Valid @RequestBody AprobarAjusteRequest request) {
        return ResponseEntity.ok(ApiResponse.exitoso(
                resolucion.aprobar(empresaId, id, request.version()), "Ajuste aprobado"));
    }

    @RequiereAccion("inventario.ajuste.aprobar")
    @PatchMapping("/{id}/rechazar")
    @Operation(summary = "Rechazar un ajuste pendiente", description = "No mueve stock y conserva el motivo")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Ajuste rechazado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Falta la versión o el motivo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ajuste no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                    description = "No está pendiente, es propio o cambió de versión")
    })
    public ResponseEntity<ApiResponse<AjusteResponse>> rechazar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.AJUSTE) @PathVariable Long id,
            @Valid @RequestBody RechazarAjusteRequest request) {
        return ResponseEntity.ok(ApiResponse.exitoso(
                resolucion.rechazar(empresaId, id, request.version(), request.motivo()), "Ajuste rechazado"));
    }

    @RequiereAccion("inventario.ajuste.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Obtener ajuste por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Ajuste encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ajuste no encontrado")
    })
    public ResponseEntity<ApiResponse<AjusteResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.AJUSTE) @PathVariable Long id) {
        AjusteResponse response = ajusteInventarioService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.ajuste.consultar")
    @GetMapping
    @Operation(summary = "Listar ajustes por empresa", description = "Lista ajustes paginados")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de ajustes")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<AjusteResponse>>> listarPorEmpresa(
            @EmpresaActual Long empresaId,
            @ParameterObject FiltroDocumentoRequest filtro,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "" + TAMANIO_PAGINA_DEFAULT) int tamanio) {
        Pageable pageable = PageRequest.of(pagina, Math.min(tamanio, MAX_RESULTADOS_PAGINA));
        Page<AjusteResponse> page = ajusteInventarioService.listarPorEmpresa(empresaId, filtro, pageable);
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(page)));
    }
}
