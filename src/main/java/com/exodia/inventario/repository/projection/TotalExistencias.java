package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;

public record TotalExistencias(long productos, long lotes, long contenedores, BigDecimal saldo, BigDecimal reservado,
                               BigDecimal noDisponible, BigDecimal disponible, BigDecimal enTransito, long vencidos,
                               long criticos, long proximos, long vigentes, long sinVencimiento,
                               BigDecimal consignado) {
}
