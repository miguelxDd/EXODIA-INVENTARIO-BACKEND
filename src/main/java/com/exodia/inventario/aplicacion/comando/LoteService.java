package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.interfaz.dto.request.ActualizarLoteRequest;
import com.exodia.inventario.interfaz.dto.response.LoteResponse;

import java.time.LocalDate;

public interface LoteService {

    Lote buscarOCrear(Long empresaId, Long productoId, String numeroLote,
                      LocalDate fechaVencimiento, Long proveedorId);

    LoteResponse actualizarEstado(Long empresaId, Long id, ActualizarLoteRequest request);
}
