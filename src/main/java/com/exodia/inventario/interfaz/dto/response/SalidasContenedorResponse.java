package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Que operaciones pueden sacar del contenedor, con las mismas reglas que al ejecutarlas")
public record SalidasContenedorResponse(
        @Schema(description = "Venta o picking. Una orden con reserva propia puede usar lo que ella reservo")
        SalidaResponse venta,
        @Schema(description = "Traslado por contenedor") SalidaResponse traslado,
        @Schema(description = "Ajuste que baja la cantidad; subirla no se impide") SalidaResponse ajuste,
        @Schema(description = "Merma del contenedor") SalidaResponse merma
) {}
