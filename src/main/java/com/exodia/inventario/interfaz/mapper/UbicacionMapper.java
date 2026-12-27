package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface UbicacionMapper {

    @Mapping(source = "bodega.id", target = "bodegaId")
    @Mapping(source = "tipoUbicacion", target = "tipoUbicacion")
    @Mapping(source = "tipoZona", target = "tipoZona")
    @Mapping(source = "nodo.id", target = "nodoId")
    @Mapping(source = "nodo.codigo", target = "nodoCodigo")
    @Mapping(target = "ruta", expression = "java(ubicacion.getNodo() == null ? null : com.exodia.inventario.domain.servicio.RutaEstructura.legible(ubicacion.getNodo()))")
    UbicacionResponse toResponse(Ubicacion ubicacion);

    List<UbicacionResponse> toResponseList(List<Ubicacion> ubicaciones);
}
