package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.vo.BloqueoCambio;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

public record CambioUnidadResponse(
        UUID cambioId,
        String estado,
        @JsonInclude(JsonInclude.Include.ALWAYS)
        @Schema(description = "CU- del documento; nulo hasta que se aplica", nullable = true)
        String numero,
        List<BloqueoCambio> bloqueos,
        ResumenCambioUnidadResponse resumen) {
}
