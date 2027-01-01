package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Respuesta de conteo fisico")
public record ConteoFisicoResponse(
    @Schema(description = "ID") Long id,
    @Schema(description = "Numero de conteo") String numeroConteo,
    @Schema(description = "ID de la bodega") Long bodegaId,
    @Schema(description = "Estado") String estado,
    @Schema(description = "Fecha de conteo") OffsetDateTime fechaConteo,
    @Schema(description = "Comentarios") String comentarios,
    @Schema(description = "ID del ajuste generado") Long ajusteGeneradoId,
    @Schema(description = "Lineas") List<ConteoLineaResponse> lineas,
    @Schema(description = "Fecha de creacion") OffsetDateTime creadoEn,
    @Schema(description = "Mientras este en progreso no muestra lo esperado") Boolean ciego,
    @Schema(description = "Alcance contado, si se creo por alcance") String alcanceTipo,
    @Schema(description = "ID del alcance") Long alcanceId,
    @Schema(description = "Usuario que lo registró; nulo si no hubo usuario") Long creadoPor,
    @Schema(description = "Constancia de que lo aprobó sin segunda firma el administrador del sistema") String notaAprobacion
) {
    public ConteoFisicoResponse(Long id, String numeroConteo, Long bodegaId, String estado, OffsetDateTime fechaConteo,
                                String comentarios, Long ajusteGeneradoId, List<ConteoLineaResponse> lineas,
                                OffsetDateTime creadoEn) {
        this(id, numeroConteo, bodegaId, estado, fechaConteo, comentarios, ajusteGeneradoId, lineas, creadoEn,
                false, null, null, null, null);
    }

    public ConteoFisicoResponse sinEsperado() {
        return new ConteoFisicoResponse(id, numeroConteo, bodegaId, estado, fechaConteo, comentarios, ajusteGeneradoId,
                lineas.stream().map(ConteoLineaResponse::sinEsperado).toList(), creadoEn, ciego, alcanceTipo, alcanceId,
                creadoPor, notaAprobacion);
    }
}
