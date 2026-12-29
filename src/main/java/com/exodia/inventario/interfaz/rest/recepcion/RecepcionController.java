package com.exodia.inventario.interfaz.rest.recepcion;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import org.springdoc.core.annotations.ParameterObject;
import com.exodia.sesion.EmpresaActual;
import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import org.springframework.web.bind.annotation.RequestHeader;
import com.exodia.inventario.aplicacion.comando.RecepcionService;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.interfaz.dto.response.RecepcionResponse;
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
@RequestMapping("/api/v1/recepciones")
@RequiredArgsConstructor
@Tag(name = "Recepciones", description = "Recepcion de inventario")
public class RecepcionController {

    // Hasta aquí la referencia que guarda Compras («inv:» + clave) permite volver a la clave.
    private static final int CLAVE_CON_COMPRAS = 124;

    private final ComandoUnico comandos;

    private final RecepcionService recepcionService;

    private final com.exodia.inventario.aplicacion.comando.MermaService mermas;

    @RequiereAccion("inventario.recepcion.crear")
    @PostMapping
    @Operation(summary = "Crear recepcion", description = "Crea una recepcion completa con contenedores y operaciones en el kardex")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Recepcion creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos invalidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Entidad no encontrada")
    })
    public ResponseEntity<ApiResponse<RecepcionResponse>> crear(
            @EmpresaActual Long empresaId,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @Valid @RequestBody CrearRecepcionRequest request) {
        if ("ORDEN_COMPRA".equals(request.tipoRecepcion()) && (clave == null || clave.length() > CLAVE_CON_COMPRAS)) {
            throw new com.exodia.inventario.exception.OperacionInvalidaException(
                    "Recibir una orden de compra exige Idempotency-Key de hasta " + CLAVE_CON_COMPRAS + " caracteres");
        }
        RecepcionResponse response = comandos.ejecutar(empresaId, RecepcionService.COMANDO, clave, request,
                RecepcionResponse.class, () -> recepcionService.crear(empresaId, clave, request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.exitoso(response, "Recepción creada exitosamente"));
    }

    @RequiereAccion("inventario.recepcion.consultar")
    @GetMapping("/merma-sugerida")
    @Operation(summary = "Merma sugerida al recibir", description = "Porcentaje configurado sobre la cantidad; 0 sin configuracion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Cantidad sugerida")
    })
    public ResponseEntity<ApiResponse<java.math.BigDecimal>> mermaSugerida(
            @EmpresaActual Long empresaId,
            @RequestParam Long productoId,
            @EnAlcance(RecursoBodega.BODEGA) @RequestParam(required = false) Long bodegaId,
            @RequestParam java.math.BigDecimal cantidad) {
        return ResponseEntity.ok(ApiResponse.exitoso(mermas.sugerir(empresaId, productoId, bodegaId, cantidad)));
    }

    @RequiereAccion("inventario.recepcion.consultar")
    @GetMapping("/{id}")
    @Operation(summary = "Obtener recepcion por ID")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Recepcion encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Recepcion no encontrada")
    })
    public ResponseEntity<ApiResponse<RecepcionResponse>> obtenerPorId(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.RECEPCION) @PathVariable Long id) {
        RecepcionResponse response = recepcionService.obtenerPorId(empresaId, id);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @RequiereAccion("inventario.recepcion.consultar")
    @GetMapping
    @Operation(summary = "Listar recepciones por empresa", description = "Lista recepciones paginadas")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de recepciones")
    })
    public ResponseEntity<ApiResponse<PaginaResponse<RecepcionResponse>>> listarPorEmpresa(
            @EmpresaActual Long empresaId,
            @ParameterObject FiltroDocumentoRequest filtro,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "" + TAMANIO_PAGINA_DEFAULT) int tamanio) {
        Pageable pageable = PageRequest.of(pagina, Math.min(tamanio, MAX_RESULTADOS_PAGINA));
        Page<RecepcionResponse> page = recepcionService.listarPorEmpresa(empresaId, filtro, pageable);
        return ResponseEntity.ok(ApiResponse.exitoso(PaginaResponse.de(page)));
    }
}
