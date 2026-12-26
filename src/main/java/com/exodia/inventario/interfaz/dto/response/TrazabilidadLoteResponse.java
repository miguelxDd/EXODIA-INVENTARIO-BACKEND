package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.enums.SemaforoVencimiento;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "De donde vino un lote, donde esta, que le paso y a quien se vendio")
public record TrazabilidadLoteResponse(
        Lote lote,
        Resumen resumen,
        List<Origen> origen,
        List<ContenedorAlcanceResponse> existencias,
        PaginaResponse<MovimientoAlcanceResponse> movimientos,
        List<Venta> ventas
) {
    public record Lote(Long id, Long productoId, String numeroLote, String codigoBarras, String estado,
                       LocalDate fechaProduccion, LocalDate fechaVencimiento, SemaforoVencimiento semaforo,
                       Long proveedorId, String notas) {
    }

    @Schema(description = "entradas y salidas excluyen los movimientos internos")
    public record Resumen(BigDecimal entradas, BigDecimal salidas, BigDecimal saldo, BigDecimal reservado,
                          BigDecimal disponible, BigDecimal enTransito) {
    }

    public record Origen(Long recepcionId, String numeroRecepcion, String tipoRecepcion, Long ordenCompraId,
                         Long referenciaOrigenId, Long proveedorId, Long bodegaId, Long contenedorId,
                         String codigoContenedor, BigDecimal cantidad, Long unidadId, OffsetDateTime fecha) {
    }

    public record Venta(Long ventaId, Long referenciaLineaId, String salida, Long salidaId, Long operacionId,
                        Long contenedorId, String codigoContenedor, BigDecimal cantidad, OffsetDateTime fecha) {
    }
}
