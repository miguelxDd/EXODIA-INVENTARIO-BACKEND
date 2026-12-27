package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import com.exodia.inventario.interfaz.dto.response.MaximoMinimoResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface MaximoMinimoMapper {

    @Mapping(source = "bodega.id", target = "bodegaId")
    @Mapping(source = "unidad.id", target = "unidadId")
    @Mapping(target = "estado", ignore = true)
    MaximoMinimoResponse toResponse(MaximoMinimo maximoMinimo);

    List<MaximoMinimoResponse> toResponseList(List<MaximoMinimo> lista);
}
