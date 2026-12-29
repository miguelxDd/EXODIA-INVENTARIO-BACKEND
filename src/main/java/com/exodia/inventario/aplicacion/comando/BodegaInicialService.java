package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.AsegurarBodegaRequest;
import com.exodia.inventario.interfaz.dto.response.BodegaAseguradaResponse;

public interface BodegaInicialService {

    /** Idempotente por código: repetirlo devuelve la que ya existe. */
    BodegaAseguradaResponse asegurar(Long empresaId, AsegurarBodegaRequest request);
}
