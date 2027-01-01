package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ContenedorExistencia(long contenedorId, String codigoBarras, long productoId, long unidadId, Long loteId,
                                   String numeroLote, LocalDate fechaVencimiento, String estado, boolean vendible,
                                   BigDecimal saldo, BigDecimal reservado, long bodegaId, long ubicacionId,
                                   String ubicacionCodigo, String nodoCodigo, long filas, String sscc,
                                   Long consignanteId) {
}
