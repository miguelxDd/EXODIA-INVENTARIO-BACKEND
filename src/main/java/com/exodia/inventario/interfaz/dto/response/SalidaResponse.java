package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Optional;

@Schema(description = "Si una operacion puede sacar del contenedor")
public record SalidaResponse(
        boolean permitida,
        @Schema(description = "Por que no; nulo si se puede") String motivo
) {
    public static SalidaResponse de(Optional<String> impedimento) {
        return new SalidaResponse(impedimento.isEmpty(), impedimento.orElse(null));
    }
}
