package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.interfaz.dto.response.ContenedorStockResponse;
import com.exodia.inventario.interfaz.dto.response.DisponibleProductoResponse;
import com.exodia.inventario.repository.projection.DisponibleProducto;
import com.exodia.inventario.interfaz.dto.response.ProductoBodegaStockResponse;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import com.exodia.inventario.repository.projection.ProductoBodegaStockProjection;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface StockMapper {

    @Mapping(source = "cantidadDisponible", target = "cantidadDisponible")
    ContenedorStockResponse toResponse(ContenedorStockProjection projection);

    List<ContenedorStockResponse> toResponseList(List<ContenedorStockProjection> projections);

    List<DisponibleProductoResponse> toDisponibles(List<DisponibleProducto> disponibles);

    @Mapping(target = "costoPromedio", ignore = true)
    ProductoBodegaStockResponse toResponse(ProductoBodegaStockProjection projection);

    List<ProductoBodegaStockResponse> toProductoBodegaResponseList(
            List<ProductoBodegaStockProjection> projections);
}
