package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Stock apartado en la zona de merma")
public record ApartadoMermaResponse(
    @Schema(description = "ID del apartado") Long id,
    @Schema(description = "Contenedor apartado; es el que se da de baja") Long contenedorId,
    @Schema(description = "Codigo de barras del contenedor apartado") String contenedorCodigo,
    @Schema(description = "Contenedor del que salio") Long contenedorOrigenId,
    @Schema(description = "Producto") Long productoId,
    @Schema(description = "Unidad de las cantidades") Long unidadId,
    @Schema(description = "Bodega") Long bodegaId,
    @Schema(description = "Ubicacion") Long ubicacionId,
    @Schema(description = "Codigo de la ubicacion") String ubicacionCodigo,
    @Schema(description = "Numero de lote") String numeroLote,
    @Schema(description = "Cantidad apartada") BigDecimal cantidad,
    @Schema(description = "Cantidad aun sin dar de baja") BigDecimal pendiente,
    @Schema(description = "Motivo") String motivoCodigo,
    @Schema(description = "Comentarios") String comentarios,
    @Schema(description = "Fecha") OffsetDateTime creadoEn,
    @Schema(description = "Usuario que lo registró; nulo si no hubo usuario") Long creadoPor,
    @Schema(description = "Ruta con nombres desde la bodega, aunque la ubicación esté inactiva")
    List<ExistenciasAlcanceResponse.Tramo> ubicacionRuta
) {
    public ApartadoMermaResponse conRuta(List<ExistenciasAlcanceResponse.Tramo> ruta) {
        return new ApartadoMermaResponse(id, contenedorId, contenedorCodigo, contenedorOrigenId, productoId, unidadId, bodegaId, ubicacionId, ubicacionCodigo, numeroLote, cantidad, pendiente, motivoCodigo, comentarios, creadoEn, creadoPor,
                ruta);
    }
}
