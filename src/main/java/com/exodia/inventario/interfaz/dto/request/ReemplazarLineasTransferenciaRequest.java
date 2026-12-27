package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Schema(description = "Lineas que sustituyen a las de una transferencia en BORRADOR")
public record ReemplazarLineasTransferenciaRequest(
        @NotEmpty @Valid @Schema(description = "Lineas") List<@NotNull TransferenciaLineaRequest> lineas
) {}
