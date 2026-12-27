package com.exodia.inventario.interfaz.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ActualizarLoteRequest(
        @Pattern(
                regexp = "ACTIVO|CUARENTENA|BLOQUEADO",
                message = "Estado debe ser ACTIVO, CUARENTENA o BLOQUEADO"
        )
        String estado,
        String notas,
        @Size(max = 100) String numeroLote,
        LocalDate fechaVencimiento,
        @Size(max = 500) String motivo
) {}
