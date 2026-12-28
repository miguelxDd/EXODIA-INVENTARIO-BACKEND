package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.extension.ApartadoMerma;
import com.exodia.inventario.interfaz.dto.response.ApartadoMermaResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ApartadoMermaMapper {

    @Mapping(target = "ubicacionRuta", ignore = true)
    @Mapping(source = "contenedor.id", target = "contenedorId")
    @Mapping(source = "contenedor.codigoBarras", target = "contenedorCodigo")
    @Mapping(source = "contenedorOrigen.id", target = "contenedorOrigenId")
    @Mapping(source = "contenedor.productoId", target = "productoId")
    @Mapping(source = "contenedor.unidad.id", target = "unidadId")
    @Mapping(source = "contenedor.bodega.id", target = "bodegaId")
    @Mapping(source = "contenedor.ubicacion.id", target = "ubicacionId")
    @Mapping(source = "contenedor.ubicacion.codigo", target = "ubicacionCodigo")
    @Mapping(source = "contenedor.numeroLote", target = "numeroLote")
    @Mapping(expression = "java(apartado.pendiente())", target = "pendiente")
    ApartadoMermaResponse toResponse(ApartadoMerma apartado);
}
