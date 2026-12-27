package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.CategoriaTipoAlmacen;
import com.exodia.inventario.domain.enums.PrioridadZona;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Cambios a la configuración del almacén; solo cambia lo que se envía")
public record ActualizarConfigAlmacenRequest(
        @NotNull @Schema(description = "Versión leída") Long version,
        @Schema(description = "Exigir apartar antes de dar de baja una merma") Boolean mermaExigeApartar,
        @Schema(description = "DESEMPATE: manda el vencimiento; ZONA_PRIMERO: manda la zona") PrioridadZona prioridadZona,
        @Valid @Schema(description = "Tipos a cambiar") List<Tipo> tipos
) {
    public record Tipo(
            @NotNull CategoriaTipoAlmacen categoria,
            @NotBlank String codigo,
            @Size(max = 60) @Schema(description = "Nombre visible; vacío vuelve al del sistema") String nombre,
            @Schema(description = "Se ofrece en altas nuevas") Boolean activo,
            Integer orden) {
    }
}
