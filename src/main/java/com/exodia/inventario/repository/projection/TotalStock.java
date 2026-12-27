package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;

public record TotalStock(long contenedores, BigDecimal valorTotal) {
}
