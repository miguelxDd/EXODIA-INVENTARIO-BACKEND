package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SalidaVentaResponse(long empresaId, long ventaId, List<Linea> lineas) {
    public record Linea(long productoId, long unidadId, BigDecimal cantidad, List<Contenedor> contenedores) {}

    public record Contenedor(long contenedorId, String codigoBarras, String numeroLote, LocalDate fechaVencimiento,
                             long ubicacionId, String ubicacionCodigo, BigDecimal cantidad,
                             @Schema(description = "Ruta con nombres desde la bodega, aunque la ubicación esté inactiva")
                             List<ExistenciasAlcanceResponse.Tramo> ubicacionRuta) {
        public Contenedor conRuta(List<ExistenciasAlcanceResponse.Tramo> ruta) {
            return new Contenedor(contenedorId, codigoBarras, numeroLote, fechaVencimiento, ubicacionId,
                    ubicacionCodigo, cantidad, ruta);
        }
    }
}
