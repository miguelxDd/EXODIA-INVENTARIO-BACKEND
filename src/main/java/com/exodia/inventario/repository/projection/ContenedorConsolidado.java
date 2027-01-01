package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ContenedorConsolidado(Long contenedorId, String codigoBarras, Long productoId, Long proveedorId,
                                    Long unidadId, Long bodegaId, Long ubicacionId, BigDecimal precioUnitario,
                                    String numeroLote, LocalDate fechaVencimiento, String estadoCodigo,
                                    BigDecimal stockCantidad, BigDecimal cantidadReservada, String sscc,
                                    Long consignanteId) {
}
