package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearAjusteVentaRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;

public interface VentaAjusteService {

    AjusteResponse crear(Long empresaId, CrearAjusteVentaRequest request);
}
