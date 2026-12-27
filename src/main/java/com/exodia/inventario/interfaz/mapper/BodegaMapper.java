package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.interfaz.dto.response.BodegaResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;


@Mapper(componentModel = "spring")
public interface BodegaMapper {

    @Mapping(source = "ubicacionStandby.id", target = "ubicacionStandbyId")
    @Mapping(target = "codigoBarras",
            expression = "java(com.exodia.inventario.domain.servicio.CodigosImpresos.bodega(bodega.getCodigo()))")
    @Mapping(target = "sucursal", ignore = true)
    BodegaResponse toResponse(Bodega bodega);
}
