package com.exodia.inventario.interfaz.rest.reportes;

import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import org.springframework.data.domain.PageRequest;
import com.exodia.sesion.EmpresaActual;
import org.springframework.security.access.prepost.PreAuthorize;
import com.exodia.inventario.aplicacion.consulta.ReporteInventarioService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.AuxiliarInventarioResponse;
import com.exodia.inventario.interfaz.dto.response.ValorizacionActualResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.List;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/reportes")
@RequiredArgsConstructor
@Tag(name = "Reportes", description = "Reportes livianos de inventario")
public class ReporteInventarioController {

    private final ReporteInventarioService reporteInventarioService;

    @GetMapping("/auxiliar-inventario")
    @Operation(summary = "Auxiliar de inventario",
            description = "Kardex de un producto, con el precio de cada movimiento y a costo promedio. Sin productoId "
                    + "devuelve una pagina de auxiliares de los productos con movimiento o saldo")
    public ResponseEntity<ApiResponse<Object>> auxiliarInventario(
            @EmpresaActual Long empresaId,
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) OffsetDateTime fechaDesde,
            @RequestParam(required = false) OffsetDateTime fechaHasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int tamanio) {
        Object respuesta = productoId != null
                ? reporteInventarioService.generarAuxiliarInventario(
                        empresaId, productoId, bodegaId, fechaDesde, fechaHasta)
                : reporteInventarioService.generarAuxiliares(empresaId, bodegaId, fechaDesde, fechaHasta,
                        PageRequest.of(Math.max(pagina, 0), Math.clamp(tamanio, 1, 200)));
        return ResponseEntity.ok(ApiResponse.exitoso(respuesta));
    }

    @GetMapping("/valorizacion-actual")
    @Operation(summary = "Valorizacion actual",
            description = "Valorizacion operativa actual por producto y bodega sin persistir una foto")
    public ResponseEntity<ApiResponse<List<ValorizacionActualResponse>>> valorizacionActual(
            @EmpresaActual Long empresaId,
            @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long productoId) {
        List<ValorizacionActualResponse> response = reporteInventarioService
                .obtenerValorizacionActual(empresaId, bodegaId, productoId);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @GetMapping("/valorizacion-actual/paginada")
    @Operation(summary = "Valorizacion actual por paginas", description = "Las mismas filas que valorizacion-actual")
    public ResponseEntity<ApiResponse<PaginaResponse<ValorizacionActualResponse>>> valorizacionPaginada(
            @EmpresaActual Long empresaId,
            @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long productoId,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "100") int tamanio) {
        return ResponseEntity.ok(ApiResponse.exitoso(reporteInventarioService.valorizacionPaginada(empresaId,
                bodegaId, productoId, PageRequest.of(Math.max(pagina, 0), Math.clamp(tamanio, 1, 1000)))));
    }
}
