package com.exodia.inventario.interfaz.rest.picking;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import org.springdoc.core.annotations.ParameterObject;
import com.exodia.inventario.aplicacion.comando.RespaldoService;
import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.interfaz.dto.request.RespaldoRequest;

import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import org.springframework.web.bind.annotation.RequestHeader;
import com.exodia.inventario.aplicacion.comando.PickingService;
import com.exodia.inventario.aplicacion.comando.SurtidoPickingService;
import com.exodia.inventario.interfaz.dto.request.CerrarPickingRequest;
import com.exodia.inventario.interfaz.dto.request.SurtirPickingRequest;
import com.exodia.inventario.interfaz.dto.response.PickingReservaResponse;
import com.exodia.inventario.interfaz.dto.request.CrearOrdenPickingRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.OrdenPickingResponse;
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
@RequestMapping("/api/v1/picking")
@RequiredArgsConstructor
@Tag(name = "Picking", description = "Ordenes de picking de inventario")
public class OrdenPickingController {

    private final ComandoUnico comandos;

    private final PickingService pickingService;

    private final RespaldoService respaldos;
    private final SurtidoPickingService surtidos;

    @RequiereAccion("inventario.picking.crear")
    @PostMapping
    @Operation(summary = "Crear orden de picking", description = "Crea una orden de picking en estado PENDIENTE")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Orden creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Entidad no encontrada")
    })
    public ResponseEntity<ApiResponse<OrdenPickingResponse>> crear(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody CrearOrdenPickingRequest request) {
        OrdenPickingResponse response = comandos.ejecutar(empresaId, "PICKING", clave, request,
                OrdenPickingResponse.class, () -> pickingService.crear(empresaId, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Orden de picking creada exitosamente"));
    }

    @RequiereAccion("inventario.picking.ejecutar")
    @PatchMapping("/{id}/ejecutar")
    @Operation(summary = "Ejecutar picking", description = "Ejecuta el picking segun la politica configurada (FEFO/FIFO/MANUAL)")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Picking ejecutado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Estado invalido"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Stock insuficiente")
    })
    public ResponseEntity<ApiResponse<OrdenPickingResponse>> ejecutar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.PICKING) @PathVariable Long id,
            @Valid @RequestBody(required = false) RespaldoRequest respaldo) {
        OrdenPickingResponse response = comandos.ejecutar(empresaId, "EJECUTAR_PICKING", id.toString(),
                respaldo == null ? id : java.util.List.of(id, respaldo), OrdenPickingResponse.class, () -> {
                    OrdenPickingResponse ejecutada = pickingService.ejecutar(empresaId, id);
                    if (respaldo != null) {
                        respaldos.registrar(empresaId, ReferenciaRespaldo.PICKING, id,
                                respaldo.documento(), respaldo.terceroId());
                    }
                    return ejecutada;
                });
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Picking ejecutado exitosamente"));
    }

    @RequiereAccion("inventario.picking.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Obtener orden de picking por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Orden encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Orden no encontrada")
    })
    public ResponseEntity<ApiResponse<OrdenPickingResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.PICKING) @PathVariable Long id) {
        OrdenPickingResponse response = pickingService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.picking.consultar")
    @GetMapping
    @Operation(summary = "Listar ordenes de picking", description = "Lista ordenes de picking paginadas por empresa")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de ordenes")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<OrdenPickingResponse>>> listarPorEmpresa(
            @EmpresaActual Long empresaId,
            @ParameterObject FiltroDocumentoRequest filtro,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "" + TAMANIO_PAGINA_DEFAULT) int tamanio) {
        Pageable pageable = PageRequest.of(pagina, Math.min(tamanio, MAX_RESULTADOS_PAGINA));
        Page<OrdenPickingResponse> page = pickingService.listarPorEmpresa(empresaId, filtro, pageable);
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(page)));
    }

    @RequiereAccion("inventario.picking.cancelar")
    @PatchMapping("/{id}/cancelar")
    @Operation(summary = "Cancelar orden de picking", description = "Cancela una orden en estado PENDIENTE")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Orden cancelada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "No se puede cancelar")
    })
    public ResponseEntity<ApiResponse<OrdenPickingResponse>> cancelar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.PICKING) @PathVariable Long id) {
        OrdenPickingResponse response = pickingService.cancelar(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Orden de picking cancelada"));
    }

    @RequiereAccion("inventario.picking.surtir")
    @PostMapping("/{id}/lineas/{lineaId}/surtidos")
    @Operation(summary = "Surtir una linea por escaneo",
            description = "Descuenta del contenedor leido lo indicado. La orden queda PARCIAL hasta completar sus lineas")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Surtido registrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "El contenedor no sirve o sobra cantidad"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Orden, linea o contenedor no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Clave repetida con otros datos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Stock insuficiente o no vendible")
    })
    public ResponseEntity<ApiResponse<OrdenPickingResponse>> surtir(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.PICKING) @PathVariable Long id,
            @PathVariable Long lineaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody SurtirPickingRequest request) {
        OrdenPickingResponse response = comandos.ejecutar(empresaId, "SURTIDO_PICKING", clave,
                java.util.List.of(id, lineaId, request), OrdenPickingResponse.class,
                () -> surtidos.surtir(empresaId, id, lineaId, request));
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Surtido registrado"));
    }

    @RequiereAccion("inventario.picking.ejecutar")
    @PatchMapping("/{id}/cerrar")
    @Operation(summary = "Cerrar orden de picking",
            description = "Cierra una orden PENDIENTE o PARCIAL y libera las reservas pendientes de su documento")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Orden cerrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "No se puede cerrar"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Orden no encontrada")
    })
    public ResponseEntity<ApiResponse<OrdenPickingResponse>> cerrar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.PICKING) @PathVariable Long id,
            @Valid @RequestBody(required = false) CerrarPickingRequest request) {
        OrdenPickingResponse response = surtidos.cerrar(empresaId, id, request == null ? null : request.motivo());
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Orden de picking cerrada"));
    }

    @RequiereAccion("inventario.picking.consultar")
    @GetMapping("/{id}/reservas")
    @Operation(summary = "Reservas de la orden", description = "Contenedores y ubicaciones reservados para su documento")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Reservas pendientes"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Orden no encontrada")
    })
    public ResponseEntity<ApiResponse<java.util.List<PickingReservaResponse>>> reservas(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.PICKING) @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.exitoso(surtidos.reservas(empresaId, id)));
    }
}

