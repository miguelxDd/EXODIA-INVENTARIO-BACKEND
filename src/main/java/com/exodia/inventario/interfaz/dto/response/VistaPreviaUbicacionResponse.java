package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Como quedaria una ubicacion antes de crearla")
public record VistaPreviaUbicacionResponse(
    @Schema(description = "Codigo sugerido o enviado") String codigo,
    @Schema(description = "Nombre") String nombre,
    @Schema(description = "Codigo de barras") String codigoBarras,
    @Schema(description = "Ya hay una ubicacion con ese codigo en la bodega") boolean codigoOcupado,
    @Schema(description = "Nodo existente del que colgaria") Long nodoId,
    @Schema(description = "Ruta legible del nodo") String ruta,
    @Schema(description = "Nodos que hay que confirmar con crearNodos") List<NodoPorCrearResponse> nodosACrear
) {}
