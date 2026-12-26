package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;

public record InventarioFisicoResponse(long productoId, long unidadId, BigDecimal cantidad, BigDecimal costoUnitario,
                                       BigDecimal costoTotal, String origen, Long cierreId) {}
