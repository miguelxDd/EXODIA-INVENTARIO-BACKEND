package com.exodia.inventario.interfaz.rest.inventario;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.interfaz.rest.acceso.FuenteInterna;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.consulta.KardexQueryService;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.OperacionResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.interfaz.mapper.OperacionMapper;
import com.exodia.inventario.repository.projection.FiltroKardex;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;

import static com.exodia.inventario.util.InventarioConstantes.MAX_RESULTADOS_PAGINA;
import static com.exodia.inventario.util.InventarioConstantes.TAMANIO_PAGINA_DEFAULT;
import com.exodia.inventario.aplicacion.consulta.RutasLegibles;

@RestController
@RequestMapping({"/api/v1/inventario/kardex", "/interno/v1/kardex"})
@RequiredArgsConstructor
@Tag(name = "Kardex", description = "Consultas de kardex (historial de operaciones)")
public class KardexController {

    private final KardexQueryService kardexQueryService;
    private final OperacionMapper operacionMapper;
    private final com.exodia.inventario.aplicacion.consulta.CostoQueryService costos;
    private final com.exodia.inventario.aplicacion.consulta.DocumentosDeReferencia documentos;
    private final RutasLegibles rutas;

    @RequiereAccion("inventario.kardex.consultar")
    @FuenteInterna
    @GetMapping
    @Operation(summary = "Consultar kardex", description = "Consulta el historial de operaciones con filtros opcionales y paginacion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Kardex paginado")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<OperacionResponse>>> consultarKardex(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @RequestParam(required = false) Long contenedorId,
            @RequestParam(required = false) String codigoBarras,
            @RequestParam(required = false) Long productoId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) OffsetDateTime fechaDesde,
            @RequestParam(required = false) OffsetDateTime fechaHasta,
            @EnAlcance(RecursoBodega.UBICACION) @RequestParam(required = false) Long ubicacionId,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) String numeroLote,
            @RequestParam(required = false) java.util.List<String> tipoOperacion,
            @RequestParam(required = false) java.util.List<Long> productoIds,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) java.util.List<Long> bodegaIds,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "" + TAMANIO_PAGINA_DEFAULT) int tamanio) {
        Pageable pageable = PageRequest.of(pagina, Math.min(tamanio, MAX_RESULTADOS_PAGINA),
                Sort.by(Sort.Direction.DESC, "fechaOperacion", "id"));
        var filtro = new FiltroKardex(contenedorId, codigoBarras, unir(productoId, productoIds),
                unir(bodegaId, bodegaIds), ubicacionId, proveedorId, numeroLote, tipoOperacion, fechaDesde, fechaHasta);
        Page<com.exodia.inventario.domain.modelo.contenedor.Operacion> page =
                kardexQueryService.consultarKardex(empresaId, filtro, sucursalId, pageable);
        Page<OperacionResponse> responsePage = new org.springframework.data.domain.PageImpl<>(
                rutas.anotar(documentos.anotar(empresaId,
                        costos.valorizar(empresaId, operacionMapper.toResponseList(page.getContent()))),
                        OperacionResponse::ubicacionId, OperacionResponse::conRuta),
                pageable, page.getTotalElements());
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(responsePage)));
    }

    private static java.util.List<Long> unir(Long uno, java.util.List<Long> varios) {
        var ids = new java.util.ArrayList<Long>(varios == null ? java.util.List.of() : varios);
        if (uno != null) {
            ids.add(uno);
        }
        return ids;
    }
}
