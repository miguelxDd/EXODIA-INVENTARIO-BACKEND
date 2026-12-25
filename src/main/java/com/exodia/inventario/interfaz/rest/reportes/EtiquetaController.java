package com.exodia.inventario.interfaz.rest.reportes;

import com.exodia.sesion.EmpresaActual;
import org.springframework.security.access.prepost.PreAuthorize;
import com.exodia.codigos.FormatoImagen;
import com.exodia.inventario.aplicacion.consulta.EtiquetaInventarioService;
import com.exodia.inventario.aplicacion.consulta.ImagenEtiqueta;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.EtiquetaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/etiquetas")
@RequiredArgsConstructor
@Tag(name = "Etiquetas", description = "Reimpresion operativa de etiquetas de inventario")
public class EtiquetaController {

    private final EtiquetaInventarioService etiquetaInventarioService;

    @GetMapping("/contenedores/{contenedorId}")
    @Operation(summary = "Generar etiqueta de contenedor")
    public ResponseEntity<ApiResponse<EtiquetaResponse>> etiquetaContenedor(
            @EmpresaActual Long empresaId,
            @PathVariable Long contenedorId) {
        EtiquetaResponse response = etiquetaInventarioService
                .generarEtiquetaContenedor(empresaId, contenedorId);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @GetMapping(value = "/contenedores/{contenedorId}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Exportar etiqueta de contenedor en ZPL")
    public ResponseEntity<String> etiquetaContenedorZpl(
            @EmpresaActual Long empresaId,
            @PathVariable Long contenedorId) {
        EtiquetaResponse response = etiquetaInventarioService
                .generarEtiquetaContenedor(empresaId, contenedorId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=contenedor-" + contenedorId + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(response.zpl());
    }

    @GetMapping(value = "/contenedores/{contenedorId}/png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Exportar etiqueta PNG con codigo de barras de contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen PNG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado")
    })
    public ResponseEntity<byte[]> etiquetaContenedorPng(
            @EmpresaActual Long empresaId,
            @PathVariable Long contenedorId) {
        ImagenEtiqueta imagen = etiquetaInventarioService
                .generarImagenContenedor(empresaId, contenedorId, FormatoImagen.PNG);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(imagen.contenido());
    }

    @GetMapping(value = "/contenedores/{contenedorId}/svg", produces = "image/svg+xml")
    @Operation(summary = "Exportar etiqueta SVG con codigo de barras de contenedor")
    public ResponseEntity<String> etiquetaContenedorSvg(
            @EmpresaActual Long empresaId,
            @PathVariable Long contenedorId) {
        EtiquetaResponse response = etiquetaInventarioService
                .generarEtiquetaContenedor(empresaId, contenedorId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("image/svg+xml"))
                .body(response.svgVistaPrevia());
    }

    @GetMapping("/ubicaciones/{ubicacionId}")
    @Operation(summary = "Generar etiqueta de ubicacion")
    public ResponseEntity<ApiResponse<EtiquetaResponse>> etiquetaUbicacion(
            @EmpresaActual Long empresaId,
            @PathVariable Long ubicacionId) {
        EtiquetaResponse response = etiquetaInventarioService
                .generarEtiquetaUbicacion(empresaId, ubicacionId);
        return ResponseEntity.ok(ApiResponse.exitoso(response));
    }

    @GetMapping(value = "/ubicaciones/{ubicacionId}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Exportar etiqueta de ubicacion en ZPL")
    public ResponseEntity<String> etiquetaUbicacionZpl(
            @EmpresaActual Long empresaId,
            @PathVariable Long ubicacionId) {
        EtiquetaResponse response = etiquetaInventarioService
                .generarEtiquetaUbicacion(empresaId, ubicacionId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=ubicacion-" + ubicacionId + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(response.zpl());
    }

    @GetMapping(value = "/ubicaciones/{ubicacionId}/png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Exportar etiqueta PNG con codigo de barras de ubicacion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen PNG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrado")
    })
    public ResponseEntity<byte[]> etiquetaUbicacionPng(
            @EmpresaActual Long empresaId,
            @PathVariable Long ubicacionId) {
        ImagenEtiqueta imagen = etiquetaInventarioService
                .generarImagenUbicacion(empresaId, ubicacionId, FormatoImagen.PNG);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(imagen.contenido());
    }

    @GetMapping(value = "/ubicaciones/{ubicacionId}/svg", produces = "image/svg+xml")
    @Operation(summary = "Exportar etiqueta SVG con codigo de barras de ubicacion")
    public ResponseEntity<String> etiquetaUbicacionSvg(
            @EmpresaActual Long empresaId,
            @PathVariable Long ubicacionId) {
        EtiquetaResponse response = etiquetaInventarioService
                .generarEtiquetaUbicacion(empresaId, ubicacionId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("image/svg+xml"))
                .body(response.svgVistaPrevia());
    }
}
