package com.exodia.inventario.interfaz.mapeador;

import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.interfaz.dto.respuesta.LoteResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface LoteMapeador {

    @Mapping(source = "empresa.id", target = "empresaId")
    @Mapping(source = "estado", target = "estado")
    @Mapping(source = "modificadoEn", target = "modificadoEn")
    LoteResponse toResponse(Lote lote);

    List<LoteResponse> toResponseList(List<Lote> lotes);
}
