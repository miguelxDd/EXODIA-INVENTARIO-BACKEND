package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Nodo de la estructura fisica de una bodega")
public record NodoResponse(
        @Schema(description = "ID del nodo") Long id,
        @Schema(description = "ID de la bodega") Long bodegaId,
        @Schema(description = "Nodo padre; vacio en la raiz") Long padreId,
        @Schema(description = "ZONA, PASILLO, ESTANTE o NIVEL") String tipo,
        @Schema(description = "Parte propia del codigo, por ejemplo P03") String segmento,
        @Schema(description = "Codigo compuesto, por ejemplo Z01-P03-E02-N4") String codigo,
        @Schema(description = "Nombre descriptivo") String nombre,
        @Schema(description = "Valor impreso en la etiqueta") String codigoBarras,
        @Schema(description = "Posicion entre hermanos") Integer orden,
        @Schema(description = "Activo") Boolean activo,
        @Schema(description = "Version para la edicion") Long version
) {}
