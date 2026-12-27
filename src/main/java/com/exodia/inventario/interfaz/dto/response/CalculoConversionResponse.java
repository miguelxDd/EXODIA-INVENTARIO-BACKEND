package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Conversion calculada sin mover inventario")
public record CalculoConversionResponse(Long conversionId, BigDecimal factor, String tipoOperacion,
                                        BigDecimal cantidadOrigen, BigDecimal cantidadDestino,
                                        boolean especificaDelProducto) {}
