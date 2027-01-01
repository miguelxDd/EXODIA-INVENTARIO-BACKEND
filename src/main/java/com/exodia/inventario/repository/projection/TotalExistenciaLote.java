package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;

public record TotalExistenciaLote(long unidadId, String unidadNombre, long filas, BigDecimal saldo,
                                  BigDecimal reservado, BigDecimal disponible, BigDecimal valor,
                                  BigDecimal consignado) {
}
