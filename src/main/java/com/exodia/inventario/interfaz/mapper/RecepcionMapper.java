package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.recepcion.Recepcion;
import com.exodia.inventario.domain.modelo.recepcion.RecepcionLinea;
import com.exodia.inventario.interfaz.dto.response.RecepcionLineaResponse;
import com.exodia.inventario.interfaz.dto.response.RecepcionResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface RecepcionMapper {

    @Mapping(source = "bodega.id", target = "bodegaId")
    @Mapping(source = "tipoRecepcion", target = "tipoRecepcion")
    RecepcionResponse toResponse(Recepcion recepcion);

    @Mapping(source = "contenedor.id", target = "contenedorId")
    @Mapping(source = "contenedor.codigoBarras", target = "codigoBarras")
    @Mapping(source = "unidad.id", target = "unidadId")
    @Mapping(source = "ubicacion.id", target = "ubicacionId")
    @Mapping(source = "contenedor.numeroSerie", target = "numeroSerie")
    @Mapping(source = "contenedor.marcaId", target = "marcaId")
    @Mapping(source = "contenedor.origenId", target = "origenId")
    @Mapping(source = "contenedor.paisOrigenCodigo", target = "paisOrigenCodigo")
    @Mapping(source = "contenedor.infoGarantia", target = "infoGarantia")
    RecepcionLineaResponse toLineaResponse(RecepcionLinea linea);

    List<RecepcionLineaResponse> toLineaResponseList(List<RecepcionLinea> lineas);
}
