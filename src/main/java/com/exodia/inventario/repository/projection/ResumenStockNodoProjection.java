package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;

public interface ResumenStockNodoProjection {

    Long getContenedores();

    BigDecimal getCantidad();
}
