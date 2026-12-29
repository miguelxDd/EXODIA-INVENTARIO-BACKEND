package com.exodia.inventario.interfaz.rest.extension;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import com.exodia.inventario.aplicacion.comando.ApartadoMermaService;
import com.exodia.inventario.interfaz.dto.request.ApartarMermaRequest;
import com.exodia.inventario.interfaz.dto.response.ApartadoMermaResponse;
import com.exodia.inventario.interfaz.dto.response.EvaluacionMermaResponse;
import org.springframework.web.bind.annotation.RequestParam;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.MermaService;
import com.exodia.inventario.interfaz.dto.request.CrearMermaPorProductoRequest;
import com.exodia.inventario.interfaz.dto.response.MermaPorProductoResponse;
import org.springframework.web.bind.annotation.RequestHeader;
import com.exodia.inventario.interfaz.dto.request.CrearMermaRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.MermaResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.exodia.inventario.aplicacion.consulta.RutasLegibles;
import java.util.List;
import org.springframework.data.domain.PageImpl;

@RestController
@RequestMapping("/api/v1/mermas")
@RequiredArgsConstructor
@Tag(name = "Mermas", description = "Registro de mermas de inventario")
public class MermaController {

    private final MermaService mermaService;

    private final ComandoUnico comandos;

    private final ApartadoMermaService apartados;

    private final RutasLegibles rutas;

    private List<MermaResponse> conRuta(List<MermaResponse> mermas) {
        return rutas.anotar(mermas, MermaResponse::ubicacionId, MermaResponse::conRuta);
    }

    private List<ApartadoMermaResponse> apartadosConRuta(List<ApartadoMermaResponse> filas) {
        return rutas.anotar(filas, ApartadoMermaResponse::ubicacionId, ApartadoMermaResponse::conRuta);
    }

    @RequiereAccion("inventario.merma.registrar")
    @PostMapping
    @Operation(summary = "Registrar merma", description = "Registra una merma manual sobre un contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Merma registrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Stock insuficiente")
    })
    public ResponseEntity<ApiResponse<MermaResponse>> registrar(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody CrearMermaRequest request) {
        MermaResponse response = comandos.ejecutarSiHayClave(empresaId, "MERMA", clave, request,
                MermaResponse.class, () -> mermaService.registrar(empresaId, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(conRuta(List.of(response)).getFirst(), "Merma registrada exitosamente"));
    }

    @RequiereAccion("inventario.merma.registrar")
    @PostMapping("/por-producto")
    @Operation(summary = "Merma por producto",
            description = "Reparte la cantidad entre contenedores segun FEFO o FIFO; con simular solo la calcula")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Reparto simulado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Merma registrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos o falta Idempotency-Key"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Clave repetida con otros datos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Stock insuficiente")
    })
    public ResponseEntity<ApiResponse<MermaPorProductoResponse>> registrarPorProducto(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody CrearMermaPorProductoRequest request) {
        if (Boolean.TRUE.equals(request.simular())) {
            return ResponseEntity.ok(ApiResponse.exitoso(mermaService.registrarPorProducto(empresaId, request),
                    "Simulacion de merma"));
        }
        MermaPorProductoResponse response = comandos.ejecutar(empresaId, "MERMA_PRODUCTO", clave, request,
                MermaPorProductoResponse.class, () -> mermaService.registrarPorProducto(empresaId, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Merma registrada exitosamente"));
    }

    @RequiereAccion("inventario.merma.registrar")
    @PostMapping("/apartar")
    @Operation(summary = "Apartar en la zona de merma",
            description = "Mueve la cantidad a la zona de merma sin darla de baja todavia; exige Idempotency-Key")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Apartado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos, sin zona de merma o sin Idempotency-Key"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor o ubicacion no encontrados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Clave repetida con otros datos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Stock insuficiente o capacidad superada")
    })
    public ResponseEntity<ApiResponse<ApartadoMermaResponse>> apartar(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody ApartarMermaRequest request) {
        ApartadoMermaResponse response = comandos.ejecutar(empresaId, "MERMA_APARTADO", clave, request,
                ApartadoMermaResponse.class, () -> apartados.apartar(empresaId, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(apartadosConRuta(List.of(response)).getFirst(), "Stock apartado en merma"));
    }

    @RequiereAccion("inventario.merma.consultar")
    @GetMapping("/apartados")
    @Operation(summary = "Apartados pendientes", description = "Stock en la zona de merma que aun no se da de baja")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Apartados")
    })
    public ResponseEntity<ApiResponse<List<ApartadoMermaResponse>>> apartados(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId) {
        return ResponseEntity.ok(ApiResponse.exitoso(apartadosConRuta(apartados.pendientes(empresaId, bodegaId))));
    }

    @RequiereAccion("inventario.merma.consultar")
    @GetMapping("/evaluacion")
    @Operation(summary = "Evaluar antes de registrar",
            description = "Disponible, limites y ubicacion de merma de un contenedor, por id o codigo leido")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Evaluacion"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado")
    })
    public ResponseEntity<ApiResponse<EvaluacionMermaResponse>> evaluar(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @RequestParam(required = false) Long contenedorId,
            @EnAlcance(RecursoBodega.CONTENEDOR_CODIGO) @RequestParam(required = false) String codigoBarras) {
        return ResponseEntity.ok(ApiResponse.exitoso(apartados.evaluar(empresaId, contenedorId, codigoBarras)));
    }

    @RequiereAccion("inventario.merma.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Obtener merma por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Merma encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Merma no encontrada")
    })
    public ResponseEntity<ApiResponse<MermaResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.MERMA) @PathVariable Long id) {
        MermaResponse response = mermaService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(conRuta(List.of(response)).getFirst()));
    }

    @RequiereAccion("inventario.merma.consultar")
    @GetMapping
    @Operation(summary = "Listar mermas por empresa", description = "Lista paginada de mermas registradas")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de mermas")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<MermaResponse>>> listarPorEmpresa(
            @EmpresaActual Long empresaId,
            @PageableDefault(size = 20, sort = {"creadoEn", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
        Page<MermaResponse> page = mermaService.listarPorEmpresa(empresaId, pageable);
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(new PageImpl<>(
                conRuta(page.getContent()), pageable, page.getTotalElements()))));
    }
}
