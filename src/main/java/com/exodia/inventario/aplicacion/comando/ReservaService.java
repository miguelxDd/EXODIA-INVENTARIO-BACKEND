package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearReservaRequest;
import com.exodia.inventario.interfaz.dto.response.ReservaResponse;

import java.util.List;

public interface ReservaService {

    ReservaResponse crear(Long empresaId, CrearReservaRequest request);

    ReservaResponse obtenerPorId(Long empresaId, Long reservaId);

    List<ReservaResponse> listarPorContenedor(Long empresaId, Long contenedorId);

    org.springframework.data.domain.Page<ReservaResponse> buscar(Long empresaId,
            com.exodia.inventario.interfaz.dto.request.FiltroReservaRequest filtro,
            org.springframework.data.domain.Pageable pageable);

    ReservaResponse cancelar(Long empresaId, Long reservaId);
}
