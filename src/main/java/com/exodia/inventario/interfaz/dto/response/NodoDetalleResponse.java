package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Detalle de un nodo con su ruta y el resumen de lo que hay bajo el")
public record NodoDetalleResponse(
        @Schema(description = "Nodo") NodoResponse nodo,
        @Schema(description = "Ruta legible, por ejemplo Bodega Central · Zona Z01 · Pasillo P03") String ruta,
        @Schema(description = "Nodos desde la raiz hasta este") List<NodoResponse> cadena,
        @Schema(description = "Hijos directos activos") List<NodoResponse> hijos,
        @Schema(description = "Resumen de todo el subarbol") Resumen resumen
) {

    @Schema(description = "Lo que hay en el nodo y en todo lo que cuelga de el")
    public record Resumen(
            @Schema(description = "Nodos descendientes activos") long nodosDescendientes,
            @Schema(description = "Ubicaciones activas") long ubicaciones,
            @Schema(description = "Contenedores con existencia") long contenedores,
            @Schema(description = "Suma de las cantidades en la unidad de cada contenedor") BigDecimal cantidad
    ) {}
}
