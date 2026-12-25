package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.interfaz.dto.request.ActualizarLoteRequest;
import com.exodia.inventario.interfaz.dto.response.LoteResponse;

import java.time.LocalDate;

/**
 * Servicio para gestion de lotes.
 * Busca o crea lotes por empresa + numero + producto.
 */
public interface LoteService {

    /**
     * Busca un lote existente o crea uno nuevo.
     *
     * @param empresaId       ID de la empresa
     * @param productoId      ID del producto
     * @param numeroLote      numero de lote
     * @param fechaVencimiento fecha de vencimiento (opcional)
     * @param proveedorId     ID del proveedor (opcional)
     * @return lote encontrado o creado
     */
    Lote buscarOCrear(Long empresaId, Long productoId, String numeroLote,
                      LocalDate fechaVencimiento, Long proveedorId);

    /**
     * Actualiza el estado y/o las notas de un lote.
     * Solo se permiten transiciones a ACTIVO, CUARENTENA o BLOQUEADO.
     *
     * @param empresaId empresa de la sesion
     * @param id      ID del lote
     * @param request datos a actualizar
     * @return lote actualizado
     */
    LoteResponse actualizarEstado(Long empresaId, Long id, ActualizarLoteRequest request);
}
