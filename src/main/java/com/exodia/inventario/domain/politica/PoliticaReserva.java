package com.exodia.inventario.domain.politica;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public class PoliticaReserva {

    public ResultadoValidacion evaluar(BigDecimal stockDisponible,
                                       BigDecimal cantidadAReservar,
                                       OffsetDateTime fechaExpiracion) {
        if (cantidadAReservar == null || cantidadAReservar.compareTo(BigDecimal.ZERO) <= 0) {
            return ResultadoValidacion.fallo("La cantidad a reservar debe ser mayor a cero");
        }

        if (stockDisponible == null || stockDisponible.compareTo(cantidadAReservar) < 0) {
            return ResultadoValidacion.fallo(String.format(
                    "Stock insuficiente para reservar: disponible=%s, solicitada=%s",
                    stockDisponible != null ? stockDisponible.toPlainString() : "0",
                    cantidadAReservar.toPlainString()));
        }

        if (fechaExpiracion != null && fechaExpiracion.isBefore(OffsetDateTime.now())) {
            return ResultadoValidacion.fallo(
                    "La fecha de expiración de la reserva debe ser futura: " + fechaExpiracion);
        }

        return ResultadoValidacion.exitoso();
    }

    public record ResultadoValidacion(boolean valido, String razon) {

        public static ResultadoValidacion exitoso() {
            return new ResultadoValidacion(true, null);
        }

        public static ResultadoValidacion fallo(String razon) {
            return new ResultadoValidacion(false, razon);
        }
    }
}
