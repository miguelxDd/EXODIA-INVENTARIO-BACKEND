package com.exodia.inventario.interfaz.rest.reportes;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.codigos.FormatoImagen;
import com.exodia.inventario.aplicacion.consulta.EtiquetaInventarioService;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.domain.enums.TipoAlcance;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/etiquetas")
@RequiredArgsConstructor
@Tag(name = "Etiquetas", description = "Etiquetas de bodegas y lotes en JSON, SVG, PNG y ZPL con Code 128, QR o GS1")
public class EtiquetaAlcanceController {

    private final EtiquetaInventarioService etiquetas;

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping({"/{recurso:bodegas|lotes}/{id}"})
    @Operation(summary = "Etiqueta de bodega o lote", description = "Incluye el ZPL y la vista previa SVG")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Etiqueta"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No existe en la empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Sin GTIN (INV-038) o sin SSCC (INV-039)")
    })
    public ApiResponse<EtiquetaResponse> etiqueta(
            @EmpresaActual Long empresaId,
            @PathVariable String recurso,
            @PathVariable Long id,
            @RequestParam(required = false) SimbologiaEtiqueta simbologia,
            @RequestParam(required = false) String plantilla) {
        return ApiResponse.exitoso(etiquetas.generarEtiqueta(empresaId, tipo(recurso), id, simbologia,
                EtiquetaController.plantillaDe(plantilla)));
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping("/{recurso:bodegas|lotes}/{id}/zpl")
    @Operation(summary = "Etiqueta de bodega o lote en ZPL")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "ZPL"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No existe en la empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Sin GTIN (INV-038) o sin SSCC (INV-039)")
    })
    public ResponseEntity<String> zpl(
            @EmpresaActual Long empresaId,
            @PathVariable String recurso,
            @PathVariable Long id,
            @RequestParam(required = false) SimbologiaEtiqueta simbologia,
            @RequestParam(required = false) String plantilla) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + recurso + "-" + id + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(etiquetas.generarEtiqueta(empresaId, tipo(recurso), id, simbologia,
                EtiquetaController.plantillaDe(plantilla)).zpl());
    }

    @RequiereAccion("inventario.etiqueta.imprimir")
    @GetMapping("/{recurso:bodegas|lotes}/{id}/{formato:png|svg}")
    @Operation(summary = "Imagen de la etiqueta de bodega o lote")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No existe en la empresa"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Sin GTIN (INV-038) o sin SSCC (INV-039)")
    })
    public ResponseEntity<byte[]> imagen(
            @EmpresaActual Long empresaId,
            @PathVariable String recurso,
            @PathVariable Long id,
            @PathVariable String formato,
            @RequestParam(required = false) SimbologiaEtiqueta simbologia,
            @RequestParam(required = false) String plantilla) {
        var imagen = etiquetas.generarImagen(empresaId, tipo(recurso), id,
                FormatoImagen.valueOf(formato.toUpperCase(java.util.Locale.ROOT)), simbologia,
                EtiquetaController.plantillaDe(plantilla));
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(imagen.mediaType())).body(imagen.contenido());
    }

    private static TipoAlcance tipo(String recurso) {
        return "bodegas".equals(recurso) ? TipoAlcance.BODEGA : TipoAlcance.LOTE;
    }
}
