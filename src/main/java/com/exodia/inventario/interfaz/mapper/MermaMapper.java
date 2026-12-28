package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.extension.RegistroMerma;
import com.exodia.inventario.interfaz.dto.response.MermaResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MermaMapper {

    @Mapping(target = "ubicacionRuta", ignore = true)
    @Mapping(source = "contenedor.id", target = "contenedorId")
    @Mapping(source = "motivoCodigo", target = "motivoCodigo")
    @Mapping(source = "operacion.id", target = "operacionId")
    @Mapping(source = "unidad.id", target = "unidadId")
    @Mapping(source = "contenedor.codigoBarras", target = "contenedorCodigo")
    @Mapping(source = "contenedor.productoId", target = "productoId")
    @Mapping(source = "contenedor.bodega.id", target = "bodegaId")
    @Mapping(source = "contenedor.ubicacion.id", target = "ubicacionId")
    @Mapping(source = "contenedor.ubicacion.codigo", target = "ubicacionCodigo")
    @Mapping(source = "contenedor.numeroLote", target = "numeroLote")
    MermaResponse toResponse(RegistroMerma registro);
}
