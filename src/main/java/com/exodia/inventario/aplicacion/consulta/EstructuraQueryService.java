package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.NodoArbolResponse;
import com.exodia.inventario.interfaz.dto.response.NodoDetalleResponse;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;

import java.util.List;

public interface EstructuraQueryService {

    List<NodoArbolResponse> arbol(Long empresaId, Long bodegaId, boolean incluirInactivos);

    NodoDetalleResponse detalle(Long empresaId, Long nodoId);

    List<UbicacionResponse> ubicaciones(Long empresaId, Long nodoId, boolean incluirDescendientes);
}
