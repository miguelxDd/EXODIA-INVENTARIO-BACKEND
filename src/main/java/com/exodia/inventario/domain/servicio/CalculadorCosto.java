package com.exodia.inventario.domain.servicio;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class CalculadorCosto {

    private static final int ESCALA = 6;

    public BigDecimal calcularPromedioPoInterado(BigDecimal stockExistente, BigDecimal costoActual,
                                                  BigDecimal cantidadNueva, BigDecimal costoNuevo) {
        if (stockExistente == null) stockExistente = BigDecimal.ZERO;
        if (costoActual == null) costoActual = BigDecimal.ZERO;
        if (cantidadNueva == null || cantidadNueva.compareTo(BigDecimal.ZERO) <= 0) {
            return costoActual;
        }
        if (costoNuevo == null) costoNuevo = BigDecimal.ZERO;

        BigDecimal valorExistente = stockExistente.multiply(costoActual);
        BigDecimal valorNuevo = cantidadNueva.multiply(costoNuevo);
        BigDecimal totalCantidad = stockExistente.add(cantidadNueva);

        if (totalCantidad.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }

        return valorExistente.add(valorNuevo)
                .divide(totalCantidad, ESCALA, RoundingMode.HALF_UP);
    }

    public BigDecimal calcularValorTotal(BigDecimal cantidad, BigDecimal precioUnitario) {
        if (cantidad == null || precioUnitario == null) {
            return BigDecimal.ZERO;
        }
        return cantidad.multiply(precioUnitario).setScale(ESCALA, RoundingMode.HALF_UP);
    }
}
