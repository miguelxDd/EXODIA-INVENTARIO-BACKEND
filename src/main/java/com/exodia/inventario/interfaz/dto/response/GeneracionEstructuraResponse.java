package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Resultado, o simulacion, de la generacion de estructura")
public record GeneracionEstructuraResponse(
        @Schema(description = "True si no se creo nada") boolean simulada,
        @Schema(description = "Elementos del plan (nodos y ubicaciones)") long total,
        @Schema(description = "Elementos nuevos") long creados,
        @Schema(description = "Elementos que ya existian y se respetaron") long existentes,
        @Schema(description = "Detalle por tipo de elemento") List<Detalle> detalle,
        @Schema(description = "Primeros codigos del plan") List<String> muestra
) {

    @Schema(description = "Cantidad por tipo")
    public record Detalle(
            @Schema(description = "ZONA, PASILLO, ESTANTE, NIVEL o UBICACION") String tipo,
            @Schema(description = "Creados") long creados,
            @Schema(description = "Ya existentes") long existentes
    ) {}
}
