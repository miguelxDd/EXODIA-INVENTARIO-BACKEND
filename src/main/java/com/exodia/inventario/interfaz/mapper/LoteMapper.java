package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.interfaz.dto.response.LoteResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface LoteMapper {

    @Mapping(source = "empresa.id", target = "empresaId")
    @Mapping(source = "estado", target = "estado")
    @Mapping(source = "modificadoEn", target = "modificadoEn")
    @Mapping(target = "codigoBarras",
            expression = "java(com.exodia.inventario.domain.servicio.CodigosImpresos.lote(lote.getId()))")
    LoteResponse toResponse(Lote lote);

    List<LoteResponse> toResponseList(List<Lote> lotes);
}
