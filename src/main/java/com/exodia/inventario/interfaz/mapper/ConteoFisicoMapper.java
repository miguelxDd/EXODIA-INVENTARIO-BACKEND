package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.conteo.ConteoFisico;
import com.exodia.inventario.domain.modelo.conteo.ConteoLinea;
import com.exodia.inventario.interfaz.dto.response.ConteoFisicoResponse;
import com.exodia.inventario.interfaz.dto.response.ConteoLineaResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ConteoFisicoMapper {

    @Mapping(source = "bodega.id", target = "bodegaId")
    @Mapping(source = "ajusteGenerado.id", target = "ajusteGeneradoId")
    ConteoFisicoResponse toResponse(ConteoFisico conteo);

    @Mapping(source = "contenedor.id", target = "contenedorId")
    @Mapping(source = "contenedor.codigoBarras", target = "codigoBarras")
    @Mapping(source = "contenedor.productoId", target = "productoId")
    @Mapping(source = "contenedor.numeroLote", target = "numeroLote")
    @Mapping(source = "contenedor.ubicacion.id", target = "ubicacionId")
    @Mapping(source = "unidad.id", target = "unidadId")
    @Mapping(target = "contadoPorMi", expression = "java(linea.getContadoPor() != null && linea.getContadoPor() == com.exodia.sesion.Sesion.auditor())")
    ConteoLineaResponse toLineaResponse(ConteoLinea linea);

    List<ConteoLineaResponse> toLineaResponseList(List<ConteoLinea> lineas);
}
