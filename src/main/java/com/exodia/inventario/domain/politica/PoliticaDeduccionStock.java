package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.enums.EstadoContenedorCodigo;

import java.math.BigDecimal;
import java.util.Set;

public class PoliticaDeduccionStock {

    private static final Set<String> ESTADOS_OPERABLES = Set.of(
            EstadoContenedorCodigo.DISPONIBLE.getCodigo(),
            EstadoContenedorCodigo.RESERVADO.getCodigo()
    );

    public ResultadoValidacion evaluar(String estadoContenedor,
                                       BigDecimal stockDisponible,
                                       BigDecimal cantidadSolicitada) {
        if (cantidadSolicitada == null || cantidadSolicitada.compareTo(BigDecimal.ZERO) <= 0) {
            return ResultadoValidacion.fallo("La cantidad a deducir debe ser mayor a cero");
        }

        if (estadoContenedor == null || !ESTADOS_OPERABLES.contains(estadoContenedor)) {
            return ResultadoValidacion.fallo(
                    "El contenedor no está en estado operable: " + estadoContenedor);
        }

        if (stockDisponible == null || stockDisponible.compareTo(cantidadSolicitada) < 0) {
            return ResultadoValidacion.fallo(String.format(
                    "Stock insuficiente: disponible=%s, solicitada=%s",
                    stockDisponible != null ? stockDisponible.toPlainString() : "0",
                    cantidadSolicitada.toPlainString()));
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
