package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RegistroControlResponse(long correlativo, LocalDate fecha, Long operacionId, String tipoOperacion,
                                      long productoId, Long bodegaId, String tipoDocumento, String numeroDocumento,
                                      LocalDate fechaDocumento, Long terceroId, String terceroNombre,
                                      String terceroPais, String origenCosto, BigDecimal entradaUnidades,
                                      BigDecimal salidaUnidades, BigDecimal saldoUnidades,
                                      @CampoDeCosto BigDecimal costoUnitario, @CampoDeCosto BigDecimal entradaMonto,
                                      @CampoDeCosto BigDecimal salidaMonto, @CampoDeCosto BigDecimal saldoMonto,
                                      Long unidadId) {}
