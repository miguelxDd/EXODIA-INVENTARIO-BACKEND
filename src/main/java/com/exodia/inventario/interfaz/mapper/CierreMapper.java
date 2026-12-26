package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.interfaz.dto.response.CierreResponse;
import com.exodia.inventario.repository.costeo.CierreRepository;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface CierreMapper {

    CierreResponse toResponse(CierreRepository.Cierre cierre, List<CierreRepository.Linea> lineas);
}
