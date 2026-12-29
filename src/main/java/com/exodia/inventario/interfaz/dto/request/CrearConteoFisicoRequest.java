package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Peticion para crear un conteo fisico")
public record CrearConteoFisicoRequest(
    @Schema(description = "ID de la bodega") @NotNull @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @Schema(description = "Comentarios") String comentarios
) {}
