package com.exodia.inventario.interfaz.rest.transferencia;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import org.springdoc.core.annotations.ParameterObject;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import com.exodia.inventario.aplicacion.comando.TransferenciaService;
import com.exodia.inventario.aplicacion.comando.traslado.CierreForzadoTransferencia;
import com.exodia.inventario.interfaz.dto.request.CierreForzadoRequest;
import com.exodia.inventario.interfaz.dto.request.ReemplazarLineasTransferenciaRequest;
import com.exodia.inventario.interfaz.dto.request.CrearTransferenciaRequest;
import com.exodia.inventario.interfaz.dto.request.RecibirTransferenciaRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.interfaz.dto.response.TransferenciaResponse;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.exodia.inventario.util.InventarioConstantes.MAX_RESULTADOS_PAGINA;
import static com.exodia.inventario.util.InventarioConstantes.TAMANIO_PAGINA_DEFAULT;

@RestController
@RequestMapping("/api/v1/transferencias")
@RequiredArgsConstructor
@Tag(name = "Transferencias", description = "Transferencias de inventario entre bodegas")
public class TransferenciaController {

    private final ComandoUnico comandos;
    private final TransferenciaService transferenciaService;
    private final CierreForzadoTransferencia cierreForzado;

    @RequiereAccion("inventario.transferencia.crear")
    @PostMapping
    @Operation(summary = "Crear transferencia", description = "Crea una transferencia en estado BORRADOR")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Transferencia creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Idempotency-Key reutilizada con otro cuerpo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Entidad no encontrada")
    })
    public ResponseEntity<ApiResponse<TransferenciaResponse>> crear(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody CrearTransferenciaRequest request) {
        TransferenciaResponse response = comandos.ejecutarSiHayClave(empresaId, "TRANSFERENCIA", clave, request,
                TransferenciaResponse.class, () -> transferenciaService.crear(empresaId, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Transferencia creada exitosamente"));
    }

    @RequiereAccion("inventario.transferencia.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Obtener transferencia por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Transferencia encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Transferencia no encontrada")
    })
    public ResponseEntity<ApiResponse<TransferenciaResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.TRANSFERENCIA) @PathVariable Long id) {
        TransferenciaResponse response = transferenciaService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.transferencia.consultar")
    @GetMapping
    @Operation(summary = "Listar transferencias", description = "Lista transferencias paginadas por empresa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de transferencias")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<TransferenciaResponse>>> listarPorEmpresa(
            @EmpresaActual Long empresaId,
            @ParameterObject FiltroDocumentoRequest filtro,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "" + TAMANIO_PAGINA_DEFAULT) int tamanio) {
        Pageable pageable = PageRequest.of(pagina, Math.min(tamanio, MAX_RESULTADOS_PAGINA));
        Page<TransferenciaResponse> page = transferenciaService.listarPorEmpresa(empresaId, filtro, pageable);
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(page)));
    }

    @RequiereAccion("inventario.transferencia.confirmar")
    @PatchMapping("/{id}/confirmar")
    @Operation(summary = "Confirmar transferencia", description = "Transicion BORRADOR -> CONFIRMADO. Con reservar=true aparta el stock de origen; sin indicarlo manda la configuracion de la empresa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Transferencia confirmada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "INV-001: stock insuficiente para reservar"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Transicion de estado invalida"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Transferencia no encontrada")
    })
    public ResponseEntity<ApiResponse<TransferenciaResponse>> confirmar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.TRANSFERENCIA_ORIGEN) @PathVariable Long id,
            @RequestParam(required = false) Boolean reservar) {
        TransferenciaResponse response = transferenciaService.confirmar(empresaId, id, reservar);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Transferencia confirmada"));
    }

    @RequiereAccion("inventario.transferencia.crear")
    @PutMapping("/{id}/lineas")
    @Operation(summary = "Reemplazar las lineas", description = "Agrega, quita o cambia lineas y contenedores; solo en BORRADOR")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lineas reemplazadas"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Linea invalida o la transferencia no esta en BORRADOR"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Transferencia, contenedor o unidad no encontrados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "INV-001: stock insuficiente")
    })
    public ResponseEntity<ApiResponse<TransferenciaResponse>> reemplazarLineas(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.TRANSFERENCIA_ORIGEN) @PathVariable Long id,
            @Valid @RequestBody ReemplazarLineasTransferenciaRequest request) {
        TransferenciaResponse response = transferenciaService.reemplazarLineas(empresaId, id, request.lineas());
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Líneas actualizadas"));
    }

    @RequiereAccion("inventario.transferencia.cerrar_forzado")
    @PatchMapping("/{id}/cierre-forzado")
    @Operation(summary = "Cerrar con faltantes",
            description = "Lo que sigue en transito se registra como faltante con un ajuste y la transferencia queda en CIERRE_FORZADO")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Transferencia cerrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Estado que no admite cierre forzado o sin motivo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Transferencia o motivo no encontrados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Idempotency-Key reutilizada con otro cuerpo")
    })
    public ResponseEntity<ApiResponse<TransferenciaResponse>> cerrarForzado(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.TRANSFERENCIA_ORIGEN) @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody CierreForzadoRequest request) {
        TransferenciaResponse response = comandos.ejecutarSiHayClave(empresaId, "CIERRE_TRANSFERENCIA", clave,
                java.util.List.of(id, request), TransferenciaResponse.class,
                () -> cierreForzado.cerrar(empresaId, id, request));
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Transferencia cerrada con faltantes"));
    }

    @RequiereAccion("inventario.transferencia.despachar")
    @PatchMapping("/{id}/despachar")
    @Operation(summary = "Despachar transferencia", description = "Transicion CONFIRMADO -> DESPACHADO -> EN_TRANSITO. Resuelve contenedores FEFO, crea operaciones de salida")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Transferencia despachada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Transicion invalida o sin stock"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Stock insuficiente")
    })
    public ResponseEntity<ApiResponse<TransferenciaResponse>> despachar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.TRANSFERENCIA_ORIGEN) @PathVariable Long id) {
        TransferenciaResponse response = transferenciaService.despachar(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Transferencia despachada"));
    }

    @RequiereAccion("inventario.transferencia.recibir")
    @PatchMapping("/{id}/recibir")
    @Operation(summary = "Recibir transferencia", description = "Transicion EN_TRANSITO -> RECIBIDO_PARCIAL o RECIBIDO_COMPLETO")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Transferencia recibida"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Transicion invalida o datos incorrectos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado en transferencia")
    })
    public ResponseEntity<ApiResponse<TransferenciaResponse>> recibir(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.TRANSFERENCIA_DESTINO) @PathVariable Long id,
            @Valid @RequestBody RecibirTransferenciaRequest request) {
        TransferenciaResponse response = transferenciaService.recibir(empresaId, id, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Transferencia recibida"));
    }

    @RequiereAccion("inventario.transferencia.cancelar")
    @PatchMapping("/{id}/cancelar")
    @Operation(summary = "Cancelar transferencia", description = "Transicion BORRADOR/CONFIRMADO -> CANCELADO")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Transferencia cancelada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "No se puede cancelar en este estado")
    })
    public ResponseEntity<ApiResponse<TransferenciaResponse>> cancelar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.TRANSFERENCIA_ORIGEN) @PathVariable Long id) {
        TransferenciaResponse response = transferenciaService.cancelar(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Transferencia cancelada"));
    }
}
