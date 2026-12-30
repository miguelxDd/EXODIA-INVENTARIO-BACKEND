package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;

public record CostoDeVentaResponse(Long ventaId, Long productoId, BigDecimal costo, BigDecimal cantidad) {}
