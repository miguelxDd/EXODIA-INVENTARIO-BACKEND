package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ActualizarConversionUnidadRequest;
import com.exodia.inventario.interfaz.dto.request.CrearConversionUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.CalculoConversionResponse;
import com.exodia.inventario.interfaz.dto.response.ConversionUnidadResponse;

import java.util.List;

/**
 * Servicio CRUD para conversiones de unidad.
 */
public interface ConversionUnidadService {

    ConversionUnidadResponse crear(Long empresaId, CrearConversionUnidadRequest request);

    ConversionUnidadResponse obtenerPorId(Long empresaId, Long conversionId);

    List<ConversionUnidadResponse> listarPorEmpresa(Long empresaId, boolean incluirInactivas);

    ConversionUnidadResponse actualizar(Long empresaId, Long conversionId, ActualizarConversionUnidadRequest request);

    void desactivar(Long empresaId, Long conversionId);

    CalculoConversionResponse calcular(Long empresaId, Long unidadOrigenId, Long unidadDestinoId, Long productoId,
                                       java.math.BigDecimal cantidad);
}
