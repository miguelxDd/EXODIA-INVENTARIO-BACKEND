package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;

public interface ProductoBodegaStockProjection {

    Long getProductoId();

    Long getBodegaId();

    Long getUnidadId();

    BigDecimal getStockCantidad();

    BigDecimal getCantidadConsignada();
}
