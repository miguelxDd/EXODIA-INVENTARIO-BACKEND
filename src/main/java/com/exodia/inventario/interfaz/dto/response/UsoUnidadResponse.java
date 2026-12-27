package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Lo que en Inventario impide desactivar una unidad")
public record UsoUnidadResponse(
    @Schema(description = "ID de la unidad") Long unidadId,
    @Schema(description = "Está en uso") boolean enUso,
    @Schema(description = "Usos, por ejemplo «2 contenedores con existencias»") List<String> usos
) {}
