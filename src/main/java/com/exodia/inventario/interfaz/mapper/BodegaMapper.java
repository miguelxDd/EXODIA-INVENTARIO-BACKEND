package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.interfaz.dto.response.BodegaResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface BodegaMapper {

    @Mapping(source = "ubicacionStandby.id", target = "ubicacionStandbyId")
    @Mapping(target = "codigoBarras",
            expression = "java(com.exodia.inventario.domain.servicio.CodigosImpresos.bodega(bodega.getCodigo()))")
    BodegaResponse toResponse(Bodega bodega);

    List<BodegaResponse> toResponseList(List<Bodega> bodegas);
}
