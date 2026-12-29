package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

public record ExistenciaCorteResponse(long productoId, long unidadId, BigDecimal cantidad, @CampoDeCosto BigDecimal costoUnitario,
                                      @CampoDeCosto BigDecimal costoTotal,
                                      @Schema(description = "Parte de la cantidad despachada entre bodegas y sin recibir")
                                      BigDecimal enTransito,
                                      @Schema(description = "Bodega pedida, o la de cada fila con desglose=bodega") Long bodegaId) {}
