package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.LoteResponse;

import java.util.List;

/**
 * Servicio de consultas de lotes. Solo lectura.
 */
public interface LoteQueryService {

    List<LoteResponse> listarPorEmpresa(Long empresaId);

    LoteResponse obtenerPorId(Long empresaId, Long id);

    List<LoteResponse> listarPorProducto(Long empresaId, Long productoId);

    /**
     * Devuelve lotes cuya fecha de vencimiento ocurre dentro de los proximos {@code dias} dias.
     * Excluye lotes ya vencidos o consumidos.
     */
    List<LoteResponse> listarPorVencer(Long empresaId, int dias);

    org.springframework.data.domain.Page<com.exodia.inventario.interfaz.dto.response.LoteResponse> buscar(Long empresaId,
            String texto, Long productoId, com.exodia.inventario.domain.enums.EstadoLote estado,
            org.springframework.data.domain.Pageable pageable);
}
