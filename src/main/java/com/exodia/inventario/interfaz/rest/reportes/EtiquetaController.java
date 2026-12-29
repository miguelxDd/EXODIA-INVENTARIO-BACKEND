package com.exodia.inventario.interfaz.rest.reportes;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.interfaz.dto.response.EtiquetasBodegaResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.UncheckedIOException;
import com.exodia.inventario.domain.enums.PlantillaGs1;
import com.exodia.inventario.exception.OperacionInvalidaException;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/etiquetas")
@RequiredArgsConstructor
@Tag(name = "Etiquetas", description = "Etiquetas de contenedores, ubicaciones y nodos de la estructura, en JSON, SVG, PNG y ZPL con Code 128, QR o GS1")
public class EtiquetaController {

    private static final String SVG = "image/svg+xml";

    private final EtiquetaInventarioService etiquetas;

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping("/contenedores/{id}")
    @Operation(summary = "Generar etiqueta de contenedor", description = "Incluye el ZPL y la vista previa SVG; CODE_128 (por defecto), QR, GS1_128, ITF_14 o GS1_DATA_MATRIX; plantilla lote-gs1 o logistica-gs1")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Etiqueta"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Simbologia invalida o codigo no imprimible"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Sin GTIN (INV-038) o sin SSCC (INV-039)")
    })
    public ResponseEntity<ApiResponse<EtiquetaResponse>> etiquetaContenedor(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @PathVariable Long id,
            @RequestParam(required = false) SimbologiaEtiqueta simbologia,
            @RequestParam(required = false) String plantilla) {
        return ResponseEntity.ok(ApiResponse.exitoso(etiquetas.generarEtiquetaContenedor(empresaId, id, simbologia, plantillaDe(plantilla))));
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/contenedores/{id}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Exportar etiqueta de contenedor en ZPL")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "ZPL"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Sin GTIN (INV-038) o sin SSCC (INV-039)")
    })
    public ResponseEntity<String> etiquetaContenedorZpl(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @PathVariable Long id,
            @RequestParam(required = false) SimbologiaEtiqueta simbologia,
            @RequestParam(required = false) String plantilla) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=contenedor-" + id + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(etiquetas.generarEtiquetaContenedor(empresaId, id, simbologia, plantillaDe(plantilla)).zpl());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/contenedores/{id}/png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Exportar etiqueta PNG de contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen PNG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Sin GTIN (INV-038) o sin SSCC (INV-039)")
    })
    public ResponseEntity<byte[]> etiquetaContenedorPng(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @PathVariable Long id,
            @RequestParam(required = false) SimbologiaEtiqueta simbologia,
            @RequestParam(required = false) String plantilla) {
        ImagenEtiqueta imagen = etiquetas.generarImagenContenedor(empresaId, id, FormatoImagen.PNG, simbologia,
                plantillaDe(plantilla));
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(imagen.contenido());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/contenedores/{id}/svg", produces = SVG)
    @Operation(summary = "Exportar etiqueta SVG de contenedor")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen SVG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Contenedor no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Sin GTIN (INV-038) o sin SSCC (INV-039)")
    })
    public ResponseEntity<String> etiquetaContenedorSvg(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.CONTENEDOR) @PathVariable Long id,
            @RequestParam(required = false) SimbologiaEtiqueta simbologia,
            @RequestParam(required = false) String plantilla) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(SVG))
                .body(etiquetas.generarEtiquetaContenedor(empresaId, id, simbologia, plantillaDe(plantilla)).svgVistaPrevia());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping("/ubicaciones/{id}")
    @Operation(summary = "Generar etiqueta de ubicacion", description = "Incluye el ZPL y la vista previa SVG; simbologia CODE_128 (por defecto) o QR")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Etiqueta"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Simbologia invalida o codigo no imprimible"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrado")
    })
    public ResponseEntity<ApiResponse<EtiquetaResponse>> etiquetaUbicacion(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.UBICACION) @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok(ApiResponse.exitoso(etiquetas.generarEtiquetaUbicacion(empresaId, id, simbologia)));
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/ubicaciones/{id}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Exportar etiqueta de ubicacion en ZPL")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "ZPL"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrado")
    })
    public ResponseEntity<String> etiquetaUbicacionZpl(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.UBICACION) @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=ubicacion-" + id + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(etiquetas.generarEtiquetaUbicacion(empresaId, id, simbologia).zpl());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/ubicaciones/{id}/png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Exportar etiqueta PNG de ubicacion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen PNG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrado")
    })
    public ResponseEntity<byte[]> etiquetaUbicacionPng(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.UBICACION) @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        ImagenEtiqueta imagen = etiquetas.generarImagenUbicacion(empresaId, id, FormatoImagen.PNG, simbologia);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(imagen.contenido());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/ubicaciones/{id}/svg", produces = SVG)
    @Operation(summary = "Exportar etiqueta SVG de ubicacion")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen SVG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Ubicacion no encontrado")
    })
    public ResponseEntity<String> etiquetaUbicacionSvg(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.UBICACION) @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(SVG))
                .body(etiquetas.generarEtiquetaUbicacion(empresaId, id, simbologia).svgVistaPrevia());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping("/nodos/{id}")
    @Operation(summary = "Generar etiqueta de nodo de la estructura", description = "Incluye el ZPL y la vista previa SVG; simbologia CODE_128 (por defecto) o QR")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Etiqueta"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Simbologia invalida o codigo no imprimible"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<ApiResponse<EtiquetaResponse>> etiquetaNodo(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.NODO) @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok(ApiResponse.exitoso(etiquetas.generarEtiquetaNodo(empresaId, id, simbologia)));
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/nodos/{id}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Exportar etiqueta de nodo de la estructura en ZPL")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "ZPL"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<String> etiquetaNodoZpl(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.NODO) @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=nodo-" + id + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(etiquetas.generarEtiquetaNodo(empresaId, id, simbologia).zpl());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/nodos/{id}/png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Exportar etiqueta PNG de nodo de la estructura")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen PNG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<byte[]> etiquetaNodoPng(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.NODO) @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        ImagenEtiqueta imagen = etiquetas.generarImagenNodo(empresaId, id, FormatoImagen.PNG, simbologia);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(imagen.contenido());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/nodos/{id}/svg", produces = SVG)
    @Operation(summary = "Exportar etiqueta SVG de nodo de la estructura")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen SVG"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Nodo no encontrado")
    })
    public ResponseEntity<String> etiquetaNodoSvg(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.NODO) @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(SVG))
                .body(etiquetas.generarEtiquetaNodo(empresaId, id, simbologia).svgVistaPrevia());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping("/bodegas/{bodegaId}/todas")
    @Operation(summary = "Cuantas etiquetas tiene toda la bodega")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Resumen"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada")
    })
    public ResponseEntity<ApiResponse<EtiquetasBodegaResponse>> resumenBodega(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @PathVariable Long bodegaId) {
        return ResponseEntity.ok(ApiResponse.exitoso(etiquetas.resumenBodega(empresaId, bodegaId)));
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping(value = "/bodegas/{bodegaId}/todas/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "ZPL de toda la bodega",
            description = "Nodos y todas las ubicaciones, con y sin nodo, sin tope; se escribe por bloques")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Archivo ZPL"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Bodega vacia o codigo no imprimible"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada")
    })
    public void bodegaZpl(
            @EmpresaActual Long empresaId,
            @EnAlcance(RecursoBodega.BODEGA) @PathVariable Long bodegaId,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia,
            @RequestParam(defaultValue = "true") boolean incluirNodos,
            @RequestParam(defaultValue = "true") boolean incluirUbicaciones,
            HttpServletResponse respuesta) {
        etiquetas.escribirBodegaZpl(empresaId, bodegaId, simbologia, incluirNodos, incluirUbicaciones, () -> {
            respuesta.setContentType("text/plain;charset=UTF-8");
            respuesta.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=bodega-" + bodegaId + ".zpl");
            try {
                return respuesta.getWriter();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    static PlantillaGs1 plantillaDe(String parametro) {
        if (parametro == null || parametro.isBlank()) return null;
        return PlantillaGs1.de(parametro)
                .orElseThrow(() -> new OperacionInvalidaException("Plantilla no admitida: " + parametro));
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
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
