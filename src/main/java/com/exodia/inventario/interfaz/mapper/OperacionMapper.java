package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.interfaz.dto.response.OperacionResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface OperacionMapper {

    @Mapping(source = "contenedor.id", target = "contenedorId")
    @Mapping(source = "bodega.id", target = "bodegaId")
    @Mapping(source = "ubicacion.id", target = "ubicacionId")
    @Mapping(source = "unidad.id", target = "unidadId")
    @Mapping(source = "tipoOperacion.codigo", target = "tipoOperacionCodigo")
    @Mapping(target = "costoUnitario", ignore = true)
    @Mapping(target = "importeCosto", ignore = true)
    @Mapping(target = "numeroDocumento", ignore = true)
    @Mapping(target = "ubicacionRuta", ignore = true)
    OperacionResponse toResponse(Operacion operacion);

    List<OperacionResponse> toResponseList(List<Operacion> operaciones);
}
