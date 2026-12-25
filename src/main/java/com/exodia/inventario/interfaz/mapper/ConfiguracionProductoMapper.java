package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.extension.ConfiguracionProducto;
import com.exodia.inventario.interfaz.dto.response.ConfiguracionProductoResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ConfiguracionProductoMapper {

    @Mapping(source = "unidadBase.id", target = "unidadBaseId")
    ConfiguracionProductoResponse toResponse(ConfiguracionProducto config);

    List<ConfiguracionProductoResponse> toResponseList(List<ConfiguracionProducto> lista);
}
