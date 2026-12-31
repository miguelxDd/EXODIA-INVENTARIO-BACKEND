package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.LoteResponse;

import java.util.List;

public interface LoteQueryService {

    LoteResponse obtenerPorId(Long empresaId, Long id);

    List<LoteResponse> listarPorProducto(Long empresaId, Long productoId);

    List<LoteResponse> listarPorVencer(Long empresaId, int dias);

    org.springframework.data.domain.Page<com.exodia.inventario.interfaz.dto.response.LoteResponse> buscar(Long empresaId,
            String texto, Long productoId, com.exodia.inventario.domain.enums.EstadoLote estado,
            org.springframework.data.domain.Pageable pageable);
}
