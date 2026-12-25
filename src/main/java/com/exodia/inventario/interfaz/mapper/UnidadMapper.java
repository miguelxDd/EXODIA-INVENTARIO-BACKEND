package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.interfaz.dto.response.UnidadResponse;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface UnidadMapper {

    UnidadResponse toResponse(Unidad unidad);

    List<UnidadResponse> toResponseList(List<Unidad> unidades);
}
