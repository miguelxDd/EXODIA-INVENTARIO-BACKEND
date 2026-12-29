package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Movimiento valorizado dentro del auxiliar de inventario")
public record AuxiliarInventarioMovimientoResponse(
    @Schema(description = "ID de la operacion") Long operacionId,
    @Schema(description = "Fecha de la operacion") OffsetDateTime fechaOperacion,
    @Schema(description = "ID del contenedor") Long contenedorId,
    @Schema(description = "Codigo de barras") String codigoBarras,
    @Schema(description = "Codigo del tipo de operacion") String tipoOperacionCodigo,
    @Schema(description = "Tipo de referencia") String tipoReferencia,
    @Schema(description = "ID de referencia") Long referenciaId,
    @Schema(description = "Cantidad con signo") BigDecimal cantidad,
    @CampoDeCosto @Schema(description = "Precio unitario historico") BigDecimal precioUnitario,
    @CampoDeCosto @Schema(description = "Valor del movimiento") BigDecimal valorMovimiento,
    @Schema(description = "Saldo acumulado en cantidad") BigDecimal saldoCantidad,
    @CampoDeCosto @Schema(description = "Saldo acumulado en valor") BigDecimal saldoValor,
    @Schema(description = "Comentarios") String comentarios,
    @Schema(description = "Unidad del movimiento") Long unidadId,
    @Schema(description = "Bodega") Long bodegaId,
    @Schema(description = "Ubicacion") Long ubicacionId,
    @Schema(description = "Numero del documento que lo origino") String numeroDocumento,
    @Schema(description = "Cantidad en la unidad base") BigDecimal cantidadBase,
    @CampoDeCosto @Schema(description = "Costo unitario aplicado, por unidad base") BigDecimal costoPromedio,
    @CampoDeCosto @Schema(description = "Importe a costo promedio") BigDecimal valorPromedio,
    @Schema(description = "Saldo en unidad base") BigDecimal saldoCantidadBase,
    @CampoDeCosto @Schema(description = "Saldo valorizado al promedio vigente") BigDecimal saldoValorPromedio,
    @Schema(description = "Unidad base en que van las cantidades base de este movimiento") Long unidadBaseId,
    @Schema(description = "Usuario que lo registró; nulo si no hubo usuario") Long creadoPor,
    @Schema(description = "Ruta con nombres desde la bodega, aunque la ubicación esté inactiva")
    List<ExistenciasAlcanceResponse.Tramo> ubicacionRuta
) {
    public AuxiliarInventarioMovimientoResponse conRuta(List<ExistenciasAlcanceResponse.Tramo> ruta) {
        return new AuxiliarInventarioMovimientoResponse(operacionId, fechaOperacion, contenedorId, codigoBarras, tipoOperacionCodigo, tipoReferencia, referenciaId, cantidad, precioUnitario, valorMovimiento, saldoCantidad, saldoValor, comentarios, unidadId, bodegaId, ubicacionId, numeroDocumento, cantidadBase, costoPromedio, valorPromedio, saldoCantidadBase, saldoValorPromedio, unidadBaseId, creadoPor,
                ruta);
    }
}
