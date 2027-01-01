package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Operacion del kardex")
public record OperacionResponse(
    @Schema(description = "ID de la operacion") Long id,
    @Schema(description = "ID del contenedor") Long contenedorId,
    @Schema(description = "Codigo de barras") String codigoBarras,
    @Schema(description = "ID del producto") Long productoId,
    @Schema(description = "ID de la bodega") Long bodegaId,
    @Schema(description = "ID de la ubicacion") Long ubicacionId,
    @Schema(description = "ID de la unidad") Long unidadId,
    @Schema(description = "Codigo del tipo de operacion") String tipoOperacionCodigo,
    @Schema(description = "Cantidad (con signo)") BigDecimal cantidad,
    @CampoDeCosto @Schema(description = "Precio unitario") BigDecimal precioUnitario,
    @Schema(description = "Numero de lote") String numeroLote,
    @Schema(description = "Fecha de vencimiento") LocalDate fechaVencimiento,
    @Schema(description = "Tipo de referencia") String tipoReferencia,
    @Schema(description = "ID de la referencia") Long referenciaId,
    @Schema(description = "Comentarios") String comentarios,
    @Schema(description = "Fecha de la operacion") OffsetDateTime fechaOperacion,
    @CampoDeCosto @Schema(description = "Costo unitario aplicado, por unidad base") BigDecimal costoUnitario,
    @CampoDeCosto @Schema(description = "Importe a costo, con signo") BigDecimal importeCosto,
    @Schema(description = "Numero del documento que lo origino") String numeroDocumento,
    @Schema(description = "Usuario que lo registró; nulo si no hubo usuario") Long creadoPor,
    @Schema(description = "Ruta con nombres desde la bodega, aunque la ubicación esté inactiva")
    List<ExistenciasAlcanceResponse.Tramo> ubicacionRuta,
    @Schema(description = "Proveedor dueño si el movimiento es de mercadería consignada") Long consignanteId
) {
    public OperacionResponse conCosto(BigDecimal unitario, BigDecimal importe) {
        return new OperacionResponse(id, contenedorId, codigoBarras, productoId, bodegaId, ubicacionId, unidadId,
                tipoOperacionCodigo, cantidad, precioUnitario, numeroLote, fechaVencimiento, tipoReferencia,
                referenciaId, comentarios, fechaOperacion, unitario, importe, numeroDocumento, creadoPor, ubicacionRuta, consignanteId);
    }

    public OperacionResponse conDocumento(String numero) {
        return new OperacionResponse(id, contenedorId, codigoBarras, productoId, bodegaId, ubicacionId, unidadId,
                tipoOperacionCodigo, cantidad, precioUnitario, numeroLote, fechaVencimiento, tipoReferencia,
                referenciaId, comentarios, fechaOperacion, costoUnitario, importeCosto, numero, creadoPor, ubicacionRuta, consignanteId);
    }

    public OperacionResponse conRuta(List<ExistenciasAlcanceResponse.Tramo> ruta) {
        return new OperacionResponse(id, contenedorId, codigoBarras, productoId, bodegaId, ubicacionId, unidadId, tipoOperacionCodigo, cantidad, precioUnitario, numeroLote, fechaVencimiento, tipoReferencia, referenciaId, comentarios, fechaOperacion, costoUnitario, importeCosto, numeroDocumento, creadoPor,
                ruta, consignanteId);
    }
}
