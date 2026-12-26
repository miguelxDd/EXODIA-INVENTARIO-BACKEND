package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.TipoAlcance;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Conteo de todo lo que hay bajo un alcance: por codigo leido o por tipo e id")
public record CrearConteoAlcanceRequest(
        @Size(max = 160) String codigo,
        TipoAlcance tipo,
        Long id,
        @Schema(description = "Quien cuenta no ve lo esperado; por defecto true") Boolean ciego,
        @Size(max = 2000) String comentarios
) {
}
