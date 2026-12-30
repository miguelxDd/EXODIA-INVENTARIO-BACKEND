package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SaldoAlCorteResponse(LocalDate fecha, BigDecimal saldo) {}
