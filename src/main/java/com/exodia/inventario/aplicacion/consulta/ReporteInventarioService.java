package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.AuxiliarInventarioResponse;
import com.exodia.inventario.interfaz.dto.response.ValorizacionActualResponse;

import java.time.OffsetDateTime;
import java.util.List;

public interface ReporteInventarioService {

    AuxiliarInventarioResponse generarAuxiliarInventario(Long empresaId,
                                                         Long productoId,
                                                         Long bodegaId,
                                                         OffsetDateTime fechaDesde,
                                                         OffsetDateTime fechaHasta);

    List<ValorizacionActualResponse> obtenerValorizacionActual(Long empresaId,
                                                               Long bodegaId,
                                                               Long productoId);

    com.exodia.inventario.interfaz.dto.response.PaginaResponse<AuxiliarInventarioResponse> generarAuxiliares(
            Long empresaId, Long bodegaId, java.time.OffsetDateTime fechaDesde, java.time.OffsetDateTime fechaHasta,
            org.springframework.data.domain.Pageable pagina);

    com.exodia.inventario.interfaz.dto.response.PaginaResponse<ValorizacionActualResponse> valorizacionPaginada(
            Long empresaId, Long bodegaId, Long productoId, org.springframework.data.domain.Pageable pagina);
}
