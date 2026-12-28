package com.exodia.inventario.interfaz.dto.response;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record LoteResponse(
        Long id,
        Long empresaId,
        String numeroLote,
        Long productoId,
        LocalDate fechaProduccion,
        LocalDate fechaVencimiento,
        Long proveedorId,
        String estado,
        String notas,
        Boolean activo,
        OffsetDateTime creadoEn,
        OffsetDateTime modificadoEn,
        String codigoBarras,
    Long creadoPor
) {}
