package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Ubicaciones por defecto de la bodega; un valor vacío deja que se elija sola")
public record ActualizarUbicacionesDefectoRequest(
        @NotNull @Schema(description = "Versión leída") Long version,
        Long recibo,
        Long merma,
        Long despacho,
        Long cuarentena
) {
}
