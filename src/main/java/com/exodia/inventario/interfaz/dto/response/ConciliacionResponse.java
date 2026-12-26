package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Resultado del cuadre de inventario de la empresa")
public record ConciliacionResponse(
        Long empresaId,
        OffsetDateTime ejecutadaEn,
        boolean cuadra,
        int totalDiferencias,
        @Schema(description = "Cada regla evaluada y cuantas diferencias encontro, hasta el tope por regla")
        List<Regla> reglas,
        List<Diferencia> diferencias
) {
    public record Regla(String regla, int invariante, String descripcion, int diferencias) {
    }

    public record Diferencia(String regla, int invariante, String entidad, Long entidadId, String esperado,
                             String encontrado, String detalle) {
    }
}
