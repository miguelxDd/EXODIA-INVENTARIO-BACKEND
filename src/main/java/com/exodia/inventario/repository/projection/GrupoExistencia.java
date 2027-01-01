package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;
import java.time.LocalDate;

public record GrupoExistencia(long productoId, long unidadId, String unidad, Long loteId, String numeroLote,
                              LocalDate vencimiento, BigDecimal saldo, BigDecimal reservado, BigDecimal noDisponible,
                              BigDecimal disponible, BigDecimal enTransito, long contenedores, long filas,
                              BigDecimal consignado) {
}
