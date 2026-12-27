package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.enums.PrioridadZona;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Configuración del almacén de la empresa")
public record ConfigAlmacenResponse(
        Long version,
        boolean mermaExigeApartar,
        PrioridadZona prioridadZona,
        List<Tipo> tiposZona,
        List<Tipo> tiposUbicacion
) {
    public record Tipo(
            String codigo,
            @Schema(description = "Nombre visible") String nombre,
            String nombreSistema,
            boolean activo,
            int orden,
            boolean retirado,
            boolean desactivable,
            @Schema(description = "Por qué no se puede desactivar") String motivoFijo,
            String efecto,
            boolean despacha,
            boolean reserva,
            boolean exigeMotivo) {
    }
}
