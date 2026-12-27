package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.interfaz.dto.response.AjusteLineaResponse;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;
import com.exodia.inventario.interfaz.dto.response.AsignacionSalidaResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface AjusteMapper {

    @Mapping(source = "bodega.id", target = "bodegaId")
    @Mapping(source = "tipoAjuste.codigo", target = "tipoAjusteCodigo")
    @Mapping(source = "tipoAjuste.nombre", target = "tipoAjusteNombre")
    @Mapping(source = "motivoAjuste.id", target = "motivoAjusteId")
    @Mapping(source = "motivoAjuste.nombre", target = "motivoAjusteNombre")
    @Mapping(target = "asignaciones", ignore = true)
    AjusteResponse toResponse(Ajuste ajuste);

    @Mapping(source = "operacion.referenciaLineaId", target = "referenciaLineaId")
    @Mapping(source = "contenedor.id", target = "contenedorId")
    @Mapping(source = "contenedor.codigoBarras", target = "codigoContenedor")
    @Mapping(source = "contenedor.lote.id", target = "loteId")
    @Mapping(source = "contenedor.numeroLote", target = "numeroLote")
    @Mapping(source = "contenedor.fechaVencimiento", target = "fechaVencimiento")
    @Mapping(expression = "java(linea.getCantidadAjuste().negate())", target = "cantidad")
    @Mapping(source = "operacion.unidad.id", target = "unidadId")
    AsignacionSalidaResponse toAsignacion(AjusteLinea linea);

    @Mapping(source = "contenedor.id", target = "contenedorId")
    @Mapping(source = "contenedor.codigoBarras", target = "codigoBarras")
    @Mapping(source = "unidad.id", target = "unidadId")
    AjusteLineaResponse toLineaResponse(AjusteLinea linea);

    List<AjusteLineaResponse> toLineaResponseList(List<AjusteLinea> lineas);
}
