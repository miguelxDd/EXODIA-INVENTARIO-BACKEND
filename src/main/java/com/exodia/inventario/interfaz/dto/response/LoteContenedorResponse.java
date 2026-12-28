package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Contenedor de un lote con su ubicacion como ruta desde la bodega")
public record LoteContenedorResponse(Long contenedorId, String codigoBarras, Long bodegaId, Long unidadId,
                                     String unidadNombre, String estadoContenedor, BigDecimal saldo,
                                     BigDecimal reservado, BigDecimal disponible,
                                     List<ExistenciasAlcanceResponse.Tramo> ruta,
    String sscc
) {
}
