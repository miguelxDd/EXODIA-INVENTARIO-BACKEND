package com.exodia.inventario.interfaz.rest.extension;

import com.exodia.sesion.EmpresaActual;
import org.springframework.security.access.prepost.PreAuthorize;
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

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/mermas")
@RequiredArgsConstructor
@Tag(name = "Mermas", description = "Registro de mermas de inventario")
public class MermaController {

    private final MermaService mermaService;

    private final ComandoUnico comandos;

    @PostMapping
    @Operation(summary = "Registrar merma", description = "Registra una merma manual sobre un contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Merma registrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Stock insuficiente")
    })
    public ResponseEntity<ApiResponse<MermaResponse>> registrar(
            @EmpresaActual Long empresaId,
            @Valid @RequestBody CrearMermaRequest request) {
        MermaResponse response = mermaService.registrar(empresaId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Merma registrada exitosamente"));
    }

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

    @GetMapping("/{id}")
    @Operation(summary = "Obtener merma por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Merma encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Merma no encontrada")
    })
    public ResponseEntity<ApiResponse<MermaResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @PathVariable Long id) {
        MermaResponse response = mermaService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @GetMapping
    @Operation(summary = "Listar mermas por empresa", description = "Lista paginada de mermas registradas")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de mermas")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<MermaResponse>>> listarPorEmpresa(
            @EmpresaActual Long empresaId,
            Pageable pageable) {
        Page<MermaResponse> page = mermaService.listarPorEmpresa(empresaId, pageable);
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(page)));
    }
}
