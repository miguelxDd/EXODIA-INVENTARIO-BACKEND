package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;

public record SaldoUbicacion(long ubicacionId, Long nodoId, long productoId, long contenedores, BigDecimal saldo) {
}
