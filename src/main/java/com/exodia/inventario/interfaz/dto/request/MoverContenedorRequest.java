package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Peticion para mover un contenedor a otra ubicacion")
public record MoverContenedorRequest(
        @NotNull
        @Schema(description = "ID de la ubicacion destino")
        @EnAlcance(RecursoBodega.UBICACION) Long ubicacionDestinoId,

        @Size(max = 500)
        @Schema(description = "Comentarios del movimiento")
        String comentarios
) {}
