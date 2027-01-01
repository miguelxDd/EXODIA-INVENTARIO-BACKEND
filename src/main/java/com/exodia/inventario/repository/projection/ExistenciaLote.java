package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExistenciaLote(long loteId, String numeroLote, long productoId, long bodegaId, String bodegaNombre,
                             long unidadId, String unidadNombre, BigDecimal saldo, BigDecimal reservado,
                             BigDecimal disponible, BigDecimal valor, LocalDate fechaVencimiento, long contenedores,
                             BigDecimal consignado) {
}
