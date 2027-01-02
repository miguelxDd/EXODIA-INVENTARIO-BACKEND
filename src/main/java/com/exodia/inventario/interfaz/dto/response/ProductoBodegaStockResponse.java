package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Stock agrupado por producto y bodega")
public record ProductoBodegaStockResponse(
    @Schema(description = "ID del producto") Long productoId,
    @Schema(description = "ID de la bodega") Long bodegaId,
    @Schema(description = "ID de la unidad") Long unidadId,
    @Schema(description = "Stock total") BigDecimal stockCantidad,
    @Schema(description = "Parte del total que es de proveedores (consignacion)") BigDecimal cantidadConsignada,
    @CampoDeCosto @Schema(description = "Costo promedio por unidad base") BigDecimal costoPromedio
) {
    @com.fasterxml.jackson.annotation.JsonProperty
    public BigDecimal cantidadPropia() {
        return stockCantidad == null || cantidadConsignada == null ? stockCantidad
                : stockCantidad.subtract(cantidadConsignada);
    }

    public ProductoBodegaStockResponse conCosto(BigDecimal costo) {
        return new ProductoBodegaStockResponse(productoId, bodegaId, unidadId, stockCantidad, cantidadConsignada, costo);
    }
}
