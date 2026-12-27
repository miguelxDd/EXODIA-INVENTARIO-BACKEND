package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

@Schema(description = "Un reemplazo de etiqueta")
public record EtiquetaReemplazoResponse(
    @Schema(description = "UBICACION o NODO") String tipo,
    @Schema(description = "ID de la ubicacion o del nodo") Long id,
    @Schema(description = "Codigo que dejo de valer") String codigoAnterior,
    @Schema(description = "Codigo que lo sustituyo") String codigoNuevo,
    @Schema(description = "Motivo") String motivo,
    @Schema(description = "Comentarios") String comentarios,
    @Schema(description = "Fecha") OffsetDateTime fecha,
    @Schema(description = "Usuario") Long usuarioId
) {}
