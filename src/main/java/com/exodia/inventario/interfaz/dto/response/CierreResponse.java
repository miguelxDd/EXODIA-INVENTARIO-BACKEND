package com.exodia.inventario.interfaz.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CierreResponse(long id, int ejercicio, LocalDate fechaCorte, String comentarios, OffsetDateTime creadoEn,
                             Long creadoPor, List<Linea> lineas) {

    /** bodegaId nulo: mercadería en tránsito entre bodegas. */
    public record Linea(long productoId, Long bodegaId, long unidadId, BigDecimal cantidad, BigDecimal cantidadKardex,
                        BigDecimal diferencia, @CampoDeCosto BigDecimal costoUnitario, @CampoDeCosto BigDecimal importeDiferencia, String motivo) {}
}
