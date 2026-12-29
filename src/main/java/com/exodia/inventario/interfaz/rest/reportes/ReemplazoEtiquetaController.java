package com.exodia.inventario.interfaz.rest.reportes;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.ReemplazoEtiquetaService;
import com.exodia.inventario.domain.enums.TipoEtiquetado;
import com.exodia.inventario.interfaz.dto.request.ReemplazarEtiquetaRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.EtiquetaReemplazoResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/etiquetas")
@RequiredArgsConstructor
@Tag(name = "Reemplazo de etiquetas", description = "Sustituir la etiqueta de una ubicacion o un nodo, con historial")
public class ReemplazoEtiquetaController {

    private final ReemplazoEtiquetaService reemplazos;
    private final ComandoUnico comandos;

    @RequiereAccion("inventario.etiqueta.reemplazar")
    @PostMapping("/ubicaciones/{id}/reemplazar")
    @Operation(summary = "Reemplazar la etiqueta de una ubicacion", description = "Exige Idempotency-Key")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Reemplazada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos o sin Idempotency-Key"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Codigo en uso o clave repetida")
    })
    public ResponseEntity<ApiResponse<EtiquetaReemplazoResponse>> ubicacion(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.UBICACION) @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody ReemplazarEtiquetaRequest request) {
        return reemplazar(empresaId, TipoEtiquetado.UBICACION, id, clave, request);
    }

    @RequiereAccion("inventario.etiqueta.reemplazar")
    @PostMapping("/nodos/{id}/reemplazar")
    @Operation(summary = "Reemplazar la etiqueta de un nodo", description = "Exige Idempotency-Key")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Reemplazada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos o sin Idempotency-Key"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Codigo en uso o clave repetida")
    })
    public ResponseEntity<ApiResponse<EtiquetaReemplazoResponse>> nodo(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.NODO) @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody ReemplazarEtiquetaRequest request) {
        return reemplazar(empresaId, TipoEtiquetado.NODO, id, clave, request);
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping("/ubicaciones/{id}/historial")
    @Operation(summary = "Historial de etiquetas de una ubicacion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Historial"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrada")
    })
    public ResponseEntity<ApiResponse<List<EtiquetaReemplazoResponse>>> historialUbicacion(
            @EmpresaActual Long empresaId, @EnAlcance(RecursoBodega.UBICACION) @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.exitoso(reemplazos.historial(empresaId, TipoEtiquetado.UBICACION, id)));
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping("/nodos/{id}/historial")
    @Operation(summary = "Historial de etiquetas de un nodo")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Historial"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<ApiResponse<List<EtiquetaReemplazoResponse>>> historialNodo(
            @EmpresaActual Long empresaId, @EnAlcance(RecursoBodega.NODO) @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.exitoso(reemplazos.historial(empresaId, TipoEtiquetado.NODO, id)));
    }

    private ResponseEntity<ApiResponse<EtiquetaReemplazoResponse>> reemplazar(Long empresaId, TipoEtiquetado tipo,
            Long id, String clave, ReemplazarEtiquetaRequest request) {
        var response = comandos.ejecutar(empresaId, "ETIQUETA_" + tipo.name(), clave, List.of(id, request),
                EtiquetaReemplazoResponse.class, () -> reemplazos.reemplazar(empresaId, tipo, id, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Etiqueta reemplazada"));
    }
}
