package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** {@code contenedores} solo viene en el detalle. Las cantidades pedidas están en la unidad base. */
public record DevolucionPendienteResponse(Long id, String numero, String ordenNumero, Long proveedorId,
                                          Long bodegaId, String motivo, List<Linea> lineas,
                                          List<Contenedor> contenedores) {

    public record Linea(Long productoId, Long unidadBaseId, BigDecimal cantidad) {}

    public record Contenedor(Long contenedorId, Long productoId, String codigoBarras, String numeroLote,
                             LocalDate fechaVencimiento, String ubicacion, Long unidadId, String unidad,
                             BigDecimal disponible) {}
}
