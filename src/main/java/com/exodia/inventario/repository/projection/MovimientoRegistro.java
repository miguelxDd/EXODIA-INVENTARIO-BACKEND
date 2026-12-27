package com.exodia.inventario.repository.projection;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MovimientoRegistro(long correlativo, LocalDate fecha, Long operacionId, String tipoOperacion,
                                 long productoId, Long bodegaId, String tipoDocumento, String numeroDocumento,
                                 LocalDate fechaDocumento, Long terceroId, String terceroNombre, String terceroPais,
                                 String origenCosto, BigDecimal entradaUnidades, BigDecimal salidaUnidades,
                                 BigDecimal saldoUnidades, BigDecimal costoUnitario, BigDecimal entradaMonto,
                                 BigDecimal salidaMonto, BigDecimal saldoMonto, Long unidadId) {}
