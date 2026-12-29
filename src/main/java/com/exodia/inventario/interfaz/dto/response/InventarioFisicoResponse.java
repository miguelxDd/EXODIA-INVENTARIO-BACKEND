package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;

public record InventarioFisicoResponse(long productoId, long unidadId, BigDecimal cantidad,
                                       @CampoDeCosto BigDecimal costoUnitario, @CampoDeCosto BigDecimal costoTotal,
                                       String origen, Long cierreId) {}
