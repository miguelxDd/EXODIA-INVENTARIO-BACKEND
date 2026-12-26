package com.exodia.inventario.interfaz.rest.reportes;

import com.exodia.codigos.FormatoImagen;
import com.exodia.inventario.aplicacion.consulta.EtiquetaInventarioService;
import com.exodia.inventario.aplicacion.consulta.ImagenEtiqueta;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.interfaz.dto.request.EtiquetaLoteRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.EtiquetaResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/etiquetas")
@RequiredArgsConstructor
@Tag(name = "Etiquetas", description = "Etiquetas de contenedores, ubicaciones y nodos de la estructura, en JSON, SVG, PNG y ZPL con CODE_128 o QR")
public class EtiquetaController {

    private static final String SVG = "image/svg+xml";

    private final EtiquetaInventarioService etiquetas;

    @GetMapping("/contenedores/{id}")
    @Operation(summary = "Generar etiqueta de contenedor", description = "Incluye el ZPL y la vista previa SVG; simbologia CODE_128 (por defecto) o QR")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Etiqueta"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Simbologia invalida o codigo no imprimible"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado")
    })
    public ResponseEntity<ApiResponse<EtiquetaResponse>> etiquetaContenedor(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok(ApiResponse.exitoso(etiquetas.generarEtiquetaContenedor(empresaId, id, simbologia)));
    }

    @GetMapping(value = "/contenedores/{id}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Exportar etiqueta de contenedor en ZPL")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "ZPL"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado")
    })
    public ResponseEntity<String> etiquetaContenedorZpl(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=contenedor-" + id + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(etiquetas.generarEtiquetaContenedor(empresaId, id, simbologia).zpl());
    }

    @GetMapping(value = "/contenedores/{id}/png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Exportar etiqueta PNG de contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen PNG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado")
    })
    public ResponseEntity<byte[]> etiquetaContenedorPng(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        ImagenEtiqueta imagen = etiquetas.generarImagenContenedor(empresaId, id, FormatoImagen.PNG, simbologia);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(imagen.contenido());
    }

    @GetMapping(value = "/contenedores/{id}/svg", produces = SVG)
    @Operation(summary = "Exportar etiqueta SVG de contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen SVG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado")
    })
    public ResponseEntity<String> etiquetaContenedorSvg(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(SVG))
                .body(etiquetas.generarEtiquetaContenedor(empresaId, id, simbologia).svgVistaPrevia());
    }

    @GetMapping("/ubicaciones/{id}")
    @Operation(summary = "Generar etiqueta de ubicacion", description = "Incluye el ZPL y la vista previa SVG; simbologia CODE_128 (por defecto) o QR")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Etiqueta"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Simbologia invalida o codigo no imprimible"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrado")
    })
    public ResponseEntity<ApiResponse<EtiquetaResponse>> etiquetaUbicacion(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok(ApiResponse.exitoso(etiquetas.generarEtiquetaUbicacion(empresaId, id, simbologia)));
    }

    @GetMapping(value = "/ubicaciones/{id}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Exportar etiqueta de ubicacion en ZPL")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "ZPL"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrado")
    })
    public ResponseEntity<String> etiquetaUbicacionZpl(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=ubicacion-" + id + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(etiquetas.generarEtiquetaUbicacion(empresaId, id, simbologia).zpl());
    }

    @GetMapping(value = "/ubicaciones/{id}/png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Exportar etiqueta PNG de ubicacion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen PNG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrado")
    })
    public ResponseEntity<byte[]> etiquetaUbicacionPng(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        ImagenEtiqueta imagen = etiquetas.generarImagenUbicacion(empresaId, id, FormatoImagen.PNG, simbologia);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(imagen.contenido());
    }

    @GetMapping(value = "/ubicaciones/{id}/svg", produces = SVG)
    @Operation(summary = "Exportar etiqueta SVG de ubicacion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen SVG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrado")
    })
    public ResponseEntity<String> etiquetaUbicacionSvg(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(SVG))
                .body(etiquetas.generarEtiquetaUbicacion(empresaId, id, simbologia).svgVistaPrevia());
    }

    @GetMapping("/nodos/{id}")
    @Operation(summary = "Generar etiqueta de nodo de la estructura", description = "Incluye el ZPL y la vista previa SVG; simbologia CODE_128 (por defecto) o QR")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Etiqueta"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Simbologia invalida o codigo no imprimible"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<ApiResponse<EtiquetaResponse>> etiquetaNodo(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok(ApiResponse.exitoso(etiquetas.generarEtiquetaNodo(empresaId, id, simbologia)));
    }

    @GetMapping(value = "/nodos/{id}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Exportar etiqueta de nodo de la estructura en ZPL")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "ZPL"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<String> etiquetaNodoZpl(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=nodo-" + id + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(etiquetas.generarEtiquetaNodo(empresaId, id, simbologia).zpl());
    }

    @GetMapping(value = "/nodos/{id}/png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Exportar etiqueta PNG de nodo de la estructura")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen PNG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<byte[]> etiquetaNodoPng(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        ImagenEtiqueta imagen = etiquetas.generarImagenNodo(empresaId, id, FormatoImagen.PNG, simbologia);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(imagen.contenido());
    }

    @GetMapping(value = "/nodos/{id}/svg", produces = SVG)
    @Operation(summary = "Exportar etiqueta SVG de nodo de la estructura")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen SVG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<String> etiquetaNodoSvg(
            @EmpresaActual Long empresaId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(SVG))
                .body(etiquetas.generarEtiquetaNodo(empresaId, id, simbologia).svgVistaPrevia());
    }

    @PostMapping(value = "/lotes/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Etiquetas en lote para Zebra",
            description = "ZPL concatenado de nodos y ubicaciones indicados, o de todo lo que cuelga de un nodo raiz; tope de 500 etiquetas por llamada")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "ZPL con una etiqueta por elemento"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Seleccion vacia o tope superado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo o ubicacion no encontrado")
    })
    public ResponseEntity<String> loteZpl(
            @EmpresaActual Long empresaId,
            @RequestBody EtiquetaLoteRequest request) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=etiquetas.zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(etiquetas.generarLoteZpl(empresaId, request));
    }
}
