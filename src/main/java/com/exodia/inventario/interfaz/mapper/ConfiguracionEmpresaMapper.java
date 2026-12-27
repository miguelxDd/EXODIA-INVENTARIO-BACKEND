package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.interfaz.dto.response.ConfiguracionEmpresaResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ConfiguracionEmpresaMapper {

    @Mapping(source = "empresa.id", target = "empresaId")
    @Mapping(source = "empresa.prefijoGs1", target = "prefijoGs1")
    @Mapping(target = "metodoCosto", constant = "PROMEDIO_PONDERADO")
    ConfiguracionEmpresaResponse toResponse(ConfiguracionEmpresa config);
}
