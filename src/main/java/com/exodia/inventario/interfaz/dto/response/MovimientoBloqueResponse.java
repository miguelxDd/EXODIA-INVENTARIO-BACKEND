package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Resultado de un movimiento en bloque")
public record MovimientoBloqueResponse(int total, List<MovimientoContenedorResponse> movimientos) {}
