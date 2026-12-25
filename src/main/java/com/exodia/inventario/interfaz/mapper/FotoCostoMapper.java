package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.extension.FotoCosto;
import com.exodia.inventario.interfaz.dto.response.FotoCostoResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FotoCostoMapper {

    @Mapping(source = "bodega.id", target = "bodegaId")
    @Mapping(source = "unidad.id", target = "unidadId")
    FotoCostoResponse toResponse(FotoCosto fotoCosto);
}
