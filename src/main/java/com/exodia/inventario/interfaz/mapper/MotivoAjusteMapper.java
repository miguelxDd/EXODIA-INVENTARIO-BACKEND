package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.ajuste.MotivoAjuste;
import com.exodia.inventario.interfaz.dto.response.MotivoAjusteResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface MotivoAjusteMapper {

    MotivoAjusteResponse toResponse(MotivoAjuste motivo);
}
