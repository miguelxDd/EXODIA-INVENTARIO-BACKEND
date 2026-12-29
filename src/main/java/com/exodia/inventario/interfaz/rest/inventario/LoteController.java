package com.exodia.inventario.interfaz.rest.inventario;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.EstadoLote;
import org.springframework.data.domain.PageRequest;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.consulta.ExistenciasAlcanceQueryService.Pagina;
import com.exodia.inventario.aplicacion.consulta.ExistenciasLoteQueryService;
import com.exodia.inventario.interfaz.dto.response.LoteContenedorResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.comando.LoteService;
import com.exodia.inventario.aplicacion.consulta.ExistenciasAlcanceQueryService;
import com.exodia.inventario.aplicacion.consulta.LoteQueryService;
import com.exodia.inventario.aplicacion.consulta.TrazabilidadLoteQueryService;
import com.exodia.inventario.interfaz.dto.response.TrazabilidadLoteResponse;
import com.exodia.inventario.interfaz.dto.request.ActualizarLoteRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.LoteResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/lotes")
@RequiredArgsConstructor
@Tag(name = "Lotes", description = "Consulta y gestion de estado de lotes de inventario")
public class LoteController {

    private final LoteQueryService loteQueryService;
    private final LoteService loteService;
    private final TrazabilidadLoteQueryService trazabilidadQueryService;
    private final ExistenciasLoteQueryService existenciasQueryService;
    private final ConfiguracionEmpresaService configuracion;

    @RequiereAccion("inventario.lote.consultar")
    @GetMapping("/buscar")
    @Operation(summary = "Buscar lotes", description = "Paginada, por numero, producto y estado; la mas reciente primero")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Pagina de lotes")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<LoteResponse>>> buscar(
            @EmpresaActual Long empresaId,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) EstadoLote estado,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanio) {
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(loteQueryService.buscar(empresaId, texto,
                productoId, estado, PageRequest.of(Math.max(pagina, 0), Math.clamp(tamanio, 1, 200))))));
    }

    @RequiereAccion("inventario.lote.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Obtener lote por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lote encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Lote no encontrado")
    })
    public ResponseEntity<ApiResponse<LoteResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.LOTE) @PathVariable Long id) {
        LoteResponse response = loteQueryService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.lote.consultar")
    @GetMapping("/{id}/contenedores")
    @Operation(summary = "Contenedores de un lote",
            description = "Codigo de barras, ruta de ubicacion, saldo y reservado de cada contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Contenedores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Lote no encontrado")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<LoteContenedorResponse>>> contenedores(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.LOTE) @PathVariable Long id,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(defaultValue = "false") boolean incluirAgotados,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanio) {
        return ResponseEntity.ok(ApiResponse.exitoso(existenciasQueryService.contenedores(empresaId, id, bodegaId,
                incluirAgotados, new Pagina(Math.max(pagina, 0), Math.clamp(tamanio, 1, 100)))));
    }

    @RequiereAccion("inventario.lote.consultar")
    @GetMapping("/{id}/trazabilidad")
    @Operation(summary = "Trazabilidad de un lote",
            description = "Origen, ubicacion actual, movimientos cronologicos y salidas por venta")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Trazabilidad"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Lote no encontrado")
    })
    public ResponseEntity<ApiResponse<TrazabilidadLoteResponse>> trazabilidad(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.LOTE) @PathVariable Long id,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "100") int tamano) {
        var movimientos = new ExistenciasAlcanceQueryService.Pagina(Math.max(pagina, 0), Math.clamp(tamano, 1, 500));
        return ResponseEntity.ok(ApiResponse.exitoso(trazabilidadQueryService.consultar(empresaId, id, movimientos)));
    }

    @RequiereAccion("inventario.lote.consultar")
    @GetMapping("/por-producto/{productoId}")
    @Operation(summary = "Listar lotes por producto")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de lotes del producto")
    })
    public ResponseEntity<ApiResponse<List<LoteResponse>>> listarPorProducto(
            @EmpresaActual Long empresaId,
            @PathVariable Long productoId) {
        List<LoteResponse> response = loteQueryService.listarPorProducto(empresaId, productoId);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.lote.consultar")
    @GetMapping("/por-vencer")
    @Operation(
            summary = "Listar lotes proximos a vencer",
            description = "Lotes que vencen dentro de los proximos dias; sin el parametro, los diasAlertaVencimiento de la empresa"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de lotes proximos a vencer")
    })
    public ResponseEntity<ApiResponse<List<LoteResponse>>> listarPorVencer(
            @EmpresaActual Long empresaId,
            @RequestParam(required = false) @Min(1) Integer dias) {
        List<LoteResponse> response = loteQueryService.listarPorVencer(empresaId, dias != null ? dias
                : configuracion.obtenerEntidadOCrear(empresaId).getDiasAlertaVencimiento());
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.lote.cambiar_estado")
    @PatchMapping("/{id}")
    @Operation(
            summary = "Actualizar un lote: estado, notas, numero y vencimiento",
            description = "Cambia el estado (ACTIVO, CUARENTENA o BLOQUEADO) y las notas. Corregir numeroLote o fechaVencimiento exige motivo, actualiza tambien los contenedores (no el kardex) y queda auditado"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lote actualizado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Estado no valido o falta el motivo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INV-031: otro lote del producto ya usa ese numero"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Lote no encontrado")
    })
    public ResponseEntity<ApiResponse<LoteResponse>> actualizarEstado(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.LOTE_COMPLETO) @PathVariable Long id,
            @Valid @RequestBody ActualizarLoteRequest request) {
        LoteResponse response = loteService.actualizarEstado(empresaId, id, request);
        return ResponseEntity.ok(ApiResponse.exitoso(response, "Lote actualizado exitosamente"));
    }
}
