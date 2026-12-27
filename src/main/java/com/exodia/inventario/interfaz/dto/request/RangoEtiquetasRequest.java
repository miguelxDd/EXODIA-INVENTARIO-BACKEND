package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Schema(description = "Codigos nuevos para imprimir antes de recibir la mercaderia")
public record RangoEtiquetasRequest(
        @Min(1) @Max(500) @Schema(description = "Cuantos codigos reservar") int cantidad,
        @Schema(description = "CODE_128 (por defecto) o QR; los contenedores admiten ademas GS1_128, ITF_14 y GS1_DATA_MATRIX") SimbologiaEtiqueta simbologia
) {}
