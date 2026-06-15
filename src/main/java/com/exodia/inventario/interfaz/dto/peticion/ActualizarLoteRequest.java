package com.exodia.inventario.interfaz.dto.peticion;

import jakarta.validation.constraints.Pattern;

public record ActualizarLoteRequest(
        @Pattern(
                regexp = "ACTIVO|CUARENTENA|BLOQUEADO",
                message = "Estado debe ser ACTIVO, CUARENTENA o BLOQUEADO"
        )
        String estado,
        String notas
) {}
