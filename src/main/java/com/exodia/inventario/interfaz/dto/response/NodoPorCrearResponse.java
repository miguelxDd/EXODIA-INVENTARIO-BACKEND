package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Nodo de estructura que la ruta en texto crearia")
public record NodoPorCrearResponse(
    @Schema(description = "ZONA, PASILLO, ESTANTE o NIVEL") String tipo,
    @Schema(description = "Codigo completo") String codigo,
    @Schema(description = "Segmento") String segmento
) {}
