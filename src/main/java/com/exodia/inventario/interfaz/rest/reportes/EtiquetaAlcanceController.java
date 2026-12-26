package com.exodia.inventario.interfaz.rest.reportes;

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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/etiquetas")
@RequiredArgsConstructor
@Tag(name = "Etiquetas", description = "Etiquetas de bodegas y lotes en JSON, SVG, PNG y ZPL con CODE_128 o QR")
public class EtiquetaAlcanceController {

    private final EtiquetaInventarioService etiquetas;

    @GetMapping({"/{recurso:bodegas|lotes}/{id}"})
    @Operation(summary = "Etiqueta de bodega o lote", description = "Incluye el ZPL y la vista previa SVG")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Etiqueta"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No existe en la empresa")
    })
    public ApiResponse<EtiquetaResponse> etiqueta(
            @EmpresaActual Long empresaId,
            @PathVariable String recurso,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ApiResponse.exitoso(etiquetas.generarEtiqueta(empresaId, tipo(recurso), id, simbologia));
    }

    @GetMapping("/{recurso:bodegas|lotes}/{id}/zpl")
    @Operation(summary = "Etiqueta de bodega o lote en ZPL")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "ZPL"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No existe en la empresa")
    })
    public ResponseEntity<String> zpl(
            @EmpresaActual Long empresaId,
            @PathVariable String recurso,
            @PathVariable Long id,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + recurso + "-" + id + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(etiquetas.generarEtiqueta(empresaId, tipo(recurso), id, simbologia).zpl());
    }

    @GetMapping("/{recurso:bodegas|lotes}/{id}/{formato:png|svg}")
    @Operation(summary = "Imagen de la etiqueta de bodega o lote")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Imagen"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No existe en la empresa")
    })
    public ResponseEntity<byte[]> imagen(
            @EmpresaActual Long empresaId,
            @PathVariable String recurso,
            @PathVariable Long id,
            @PathVariable String formato,
            @RequestParam(defaultValue = "CODE_128") SimbologiaEtiqueta simbologia) {
        var imagen = etiquetas.generarImagen(empresaId, tipo(recurso), id,
                FormatoImagen.valueOf(formato.toUpperCase(java.util.Locale.ROOT)), simbologia);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(imagen.mediaType())).body(imagen.contenido());
    }

    private static TipoAlcance tipo(String recurso) {
        return "bodegas".equals(recurso) ? TipoAlcance.BODEGA : TipoAlcance.LOTE;
    }
}
