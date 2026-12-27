package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Ubicaciones por defecto de una bodega")
public record UbicacionesDefectoResponse(
        Long bodegaId,
        Long version,
        Eleccion recibo,
        Eleccion merma,
        Eleccion despacho,
        Eleccion cuarentena
) {
    public record Eleccion(
            Long configuradaId,
            Long efectivaId,
            String efectivaCodigo,
            @Schema(description = "CONFIGURADA, AUTOMATICA o NINGUNA") String origen) {
    }
}
