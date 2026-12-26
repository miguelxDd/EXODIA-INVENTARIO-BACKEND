package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.interfaz.dto.response.NodoResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface NodoEstructuraMapper {

    @Mapping(source = "bodega.id", target = "bodegaId")
    @Mapping(source = "padre.id", target = "padreId")
    NodoResponse toResponse(NodoEstructura nodo);

    List<NodoResponse> toResponseList(List<NodoEstructura> nodos);
}
