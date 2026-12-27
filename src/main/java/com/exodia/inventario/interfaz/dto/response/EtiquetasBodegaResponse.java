package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cuantas etiquetas tiene una bodega completa")
public record EtiquetasBodegaResponse(
    @Schema(description = "Bodega") Long bodegaId,
    @Schema(description = "Nodos de la estructura") int nodos,
    @Schema(description = "Ubicaciones, con y sin nodo") int ubicaciones,
    @Schema(description = "Total") int total
) {}
