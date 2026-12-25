package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.interfaz.dto.response.AjusteLineaResponse;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface AjusteMapper {

    @Mapping(source = "bodega.id", target = "bodegaId")
    @Mapping(source = "tipoAjuste.codigo", target = "tipoAjusteCodigo")
    @Mapping(source = "tipoAjuste.nombre", target = "tipoAjusteNombre")
    AjusteResponse toResponse(Ajuste ajuste);

    @Mapping(source = "contenedor.id", target = "contenedorId")
    @Mapping(source = "contenedor.codigoBarras", target = "codigoBarras")
    AjusteLineaResponse toLineaResponse(AjusteLinea linea);

    List<AjusteLineaResponse> toLineaResponseList(List<AjusteLinea> lineas);
}
