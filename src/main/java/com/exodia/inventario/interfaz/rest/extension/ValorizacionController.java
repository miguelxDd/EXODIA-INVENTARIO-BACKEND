package com.exodia.inventario.interfaz.rest.extension;

import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import com.exodia.inventario.interfaz.dto.response.SaldoAlCorteResponse;
import com.exodia.inventario.aplicacion.consulta.SaldoAlCorteQueryService;
import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.ExigeTodaLaEmpresa;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.ValorizacionService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.FotoCostoResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.exodia.inventario.util.InventarioConstantes.MAX_RESULTADOS_PAGINA;
import static com.exodia.inventario.util.InventarioConstantes.TAMANIO_PAGINA_DEFAULT;

@RestController
@ExigeTodaLaEmpresa
@RequestMapping("/api/v1/valorizacion")
@RequiredArgsConstructor
@Tag(name = "Valorizacion", description = "Valorizacion de inventario y fotos de costo")
public class ValorizacionController {

    private final com.exodia.inventario.aplicacion.consulta.CostoDeVentaQueryService costosDeVenta;
    private final ValorizacionService valorizacionService;
    private final SaldoAlCorteQueryService cortes;

    @GetMapping("/costos-venta")
    @RequiereAccion("inventario.costo.consultar")
    @Operation(summary = "Costo de salida por venta y producto")
    public ApiResponse<java.util.List<com.exodia.inventario.interfaz.dto.response.CostoDeVentaResponse>> costosDeVenta(
            @EmpresaActual Long empresaId,
            @org.springframework.web.bind.annotation.RequestParam
            @jakarta.validation.constraints.Size(min = 1, max = 100) java.util.List<Long> ventaIds) {
        return ApiResponse.exitoso(costosDeVenta.deVentas(empresaId, ventaIds));
    }

    @RequiereAccion("inventario.costo.consultar")
    @GetMapping("/saldo")
    @Operation(summary = "Valor del inventario a una fecha")
    public ResponseEntity<ApiResponse<SaldoAlCorteResponse>> saldoAlCorte(@EmpresaActual Long empresaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ResponseEntity.ok(ApiResponse.exitoso(cortes.valor(empresaId, fecha)));
    }

    @RequiereAccion("inventario.valorizacion.generar")
    @PostMapping("/foto-costo")
    @Operation(summary = "Generar foto de costo", description = "Genera una foto de costo del inventario actual")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Foto generada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Empresa no encontrada")
    })
    public ResponseEntity<ApiResponse<Void>> generarFotoCosto(
            @EmpresaActual Long empresaId) {
        valorizacionService.generarFotoCosto(empresaId);
        return ResponseEntity.ok(ApiResponse.exitoso(null, "Foto de costo generada exitosamente"));
    }

    @RequiereAccion("inventario.costo.consultar")
    @GetMapping("/fotos-costo")
    @Operation(summary = "Listar fotos de costo", description = "Lista fotos de costo paginadas")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de fotos")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<FotoCostoResponse>>> listarFotosCosto(
            @EmpresaActual Long empresaId,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "" + TAMANIO_PAGINA_DEFAULT) int tamanio) {
        Pageable pageable = PageRequest.of(pagina, Math.min(tamanio, MAX_RESULTADOS_PAGINA));
        Page<FotoCostoResponse> page = valorizacionService.listarFotosCosto(empresaId, pageable);
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(page)));
    }
}
