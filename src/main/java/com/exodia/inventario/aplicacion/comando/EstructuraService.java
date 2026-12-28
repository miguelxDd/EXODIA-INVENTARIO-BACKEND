package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ActualizarNodoRequest;
import com.exodia.inventario.interfaz.dto.request.CrearNodoRequest;
import com.exodia.inventario.interfaz.dto.response.NodoResponse;

public interface EstructuraService {

    NodoResponse crearNodo(Long empresaId, CrearNodoRequest request);

    NodoResponse actualizarNodo(Long empresaId, Long nodoId, ActualizarNodoRequest request);

    void desactivarNodo(Long empresaId, Long nodoId);
}
