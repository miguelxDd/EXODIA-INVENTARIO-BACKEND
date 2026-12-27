package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SalidaVentaResponse(long empresaId, long ventaId, List<Linea> lineas) {
    public record Linea(long productoId, long unidadId, BigDecimal cantidad, List<Contenedor> contenedores) {}

    public record Contenedor(long contenedorId, String codigoBarras, String numeroLote, LocalDate fechaVencimiento,
                             long ubicacionId, String ubicacionCodigo, BigDecimal cantidad) {}
}
