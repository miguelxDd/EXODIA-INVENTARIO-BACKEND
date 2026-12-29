package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Totales de la consulta consolidada con los mismos filtros")
public record TotalStockResponse(long contenedores, @CampoDeCosto BigDecimal valorTotal) {}
