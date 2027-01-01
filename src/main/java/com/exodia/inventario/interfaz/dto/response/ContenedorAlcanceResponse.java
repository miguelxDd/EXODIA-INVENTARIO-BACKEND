package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.enums.SemaforoVencimiento;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ContenedorAlcanceResponse(Long contenedorId, String codigoBarras, Long productoId, Long unidadId,
                                        Long loteId, String numeroLote, LocalDate fechaVencimiento,
                                        SemaforoVencimiento semaforo, String estado, BigDecimal saldo,
                                        BigDecimal reservado, BigDecimal disponible, Long bodegaId, Long ubicacionId,
                                        String ubicacionCodigo, String nodoCodigo, String sscc, Long consignanteId) {
}
