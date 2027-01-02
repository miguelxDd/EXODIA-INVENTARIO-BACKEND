package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.enums.EstadoVencimientoLote;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Existencias por lote y bodega")
public record ExistenciasPorLoteResponse(
        PaginaResponse<Fila> lotes,
        @Schema(description = "Totales de todo el filtro, uno por unidad") List<Total> totales
) {
    public record Fila(Long loteId, String numeroLote, Long productoId,
                       @Schema(description = "SKU; vacio si Catalogo no responde") String productoSku,
                       @Schema(description = "Nombre; vacio si Catalogo no responde") String productoNombre,
                       Long bodegaId, String bodegaNombre, Long unidadId, String unidadNombre, BigDecimal saldo,
                       BigDecimal reservado,
                       @Schema(description = "Cero si esta vencido, bloqueado o en cuarentena") BigDecimal disponible,
                       @CampoDeCosto @Schema(description = "Saldo por precio unitario de cada contenedor") BigDecimal valor,
                       LocalDate fechaVencimiento, Long diasParaVencer, EstadoVencimientoLote estado,
                       @Schema(description = "Contenedores con saldo") long contenedores,
                       @Schema(description = "Parte del saldo que es de proveedores") BigDecimal consignado) {

        @com.fasterxml.jackson.annotation.JsonProperty
        public BigDecimal propio() {
            return saldo == null || consignado == null ? null : saldo.subtract(consignado);
        }
    }

    public record Total(Long unidadId, String unidadNombre, long filas, BigDecimal saldo, BigDecimal reservado,
                        BigDecimal disponible, @CampoDeCosto BigDecimal valor,
                        BigDecimal consignado) {

        @com.fasterxml.jackson.annotation.JsonProperty
        public BigDecimal propio() {
            return saldo == null || consignado == null ? null : saldo.subtract(consignado);
        }
    }
}
