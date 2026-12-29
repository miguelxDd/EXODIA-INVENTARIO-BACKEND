package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Datos para crear un ajuste de inventario")
public record CrearAjusteRequest(
    @NotNull @Schema(description = "ID de la bodega") @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @NotBlank @Size(max = 30) @Schema(description = "Codigo del tipo de ajuste: CANTIDAD, PRECIO, CANTIDAD_PRECIO") String tipoAjusteCodigo,
    @Size(max = 2000) @Schema(description = "Motivo del ajuste") String motivo,
    @NotEmpty @Valid @Schema(description = "Lineas del ajuste") List<AjusteLineaRequest> lineas,
    @Valid @Schema(description = "Documento de respaldo (art. 142-A)") DocumentoRequest documento,
    @Schema(description = "Cliente o proveedor relacionado") Long terceroId,
    @Schema(description = "Motivo de ajuste del catalogo de la empresa") Long motivoAjusteId
) {
    public CrearAjusteRequest(Long bodegaId, String tipoAjusteCodigo, String motivo, List<AjusteLineaRequest> lineas) {
        this(bodegaId, tipoAjusteCodigo, motivo, lineas, null, null, null);
    }
}
