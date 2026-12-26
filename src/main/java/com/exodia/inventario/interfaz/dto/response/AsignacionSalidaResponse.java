package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Cantidad descontada de un contenedor para una linea de venta")
public record AsignacionSalidaResponse(
        Long referenciaLineaId,
        Long contenedorId,
        String codigoContenedor,
        Long loteId,
        String numeroLote,
        LocalDate fechaVencimiento,
        @Schema(description = "Cantidad en unidad base, positiva") BigDecimal cantidad,
        Long unidadId
) {
}
