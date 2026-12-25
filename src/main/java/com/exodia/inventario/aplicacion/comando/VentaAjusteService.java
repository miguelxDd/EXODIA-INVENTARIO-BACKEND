package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearAjusteVentaRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;

/**
 * Ajusta inventario contra una venta/factura ya confirmada en el dominio comercial.
 */
public interface VentaAjusteService {

    AjusteResponse crear(Long empresaId, CrearAjusteVentaRequest request);
}
