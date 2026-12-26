package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;

public record CostoOperacion(BigDecimal costoUnitario, BigDecimal importe) {}
