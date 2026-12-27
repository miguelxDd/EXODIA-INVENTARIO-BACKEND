package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.estructura.EtiquetaReemplazada;
import com.exodia.inventario.interfaz.dto.response.EtiquetaReemplazoResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface EtiquetaReemplazoMapper {

    @Mapping(source = "referenciaId", target = "id")
    @Mapping(source = "creadoEn", target = "fecha")
    @Mapping(source = "creadoPor", target = "usuarioId")
    EtiquetaReemplazoResponse toResponse(EtiquetaReemplazada etiqueta);
}
