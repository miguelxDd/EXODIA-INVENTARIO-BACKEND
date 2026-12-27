package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.enums.EstadoStock;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Conteo de configuraciones por estado")
public record ResumenMaximoMinimoResponse(long total, long debajo, long enRango, long arriba) {

    public static ResumenMaximoMinimoResponse de(List<MaximoMinimoResponse> reglas) {
        return new ResumenMaximoMinimoResponse(reglas.size(), contar(reglas, EstadoStock.DEBAJO),
                contar(reglas, EstadoStock.EN_RANGO), contar(reglas, EstadoStock.ARRIBA));
    }

    private static long contar(List<MaximoMinimoResponse> reglas, EstadoStock estado) {
        return reglas.stream().filter(r -> r.estado() == estado).count();
    }
}
