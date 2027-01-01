package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.interfaz.dto.response.ConsumoConsignacionResponse;
import com.exodia.inventario.repository.projection.ConsumoConsignado;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ConsignacionMapper {

    @Mapping(source = "cantidad", target = "cantidadBase")
    ConsumoConsignacionResponse toResponse(ConsumoConsignado consumo);

    List<ConsumoConsignacionResponse> toResponseList(List<ConsumoConsignado> consumos);
}
