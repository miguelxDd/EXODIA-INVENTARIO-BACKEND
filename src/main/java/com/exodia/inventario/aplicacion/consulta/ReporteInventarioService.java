package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.AuxiliarInventarioResponse;
import com.exodia.inventario.interfaz.dto.response.ValorizacionActualResponse;

import java.time.OffsetDateTime;
import java.util.List;

public interface ReporteInventarioService {

    AuxiliarInventarioResponse generarAuxiliarInventario(Long empresaId,
                                                         Long productoId,
                                                         Long bodegaId,
                                                         Long sucursalId,
                                                         OffsetDateTime fechaDesde,
                                                         OffsetDateTime fechaHasta);

    com.exodia.inventario.interfaz.dto.response.PaginaResponse<AuxiliarInventarioResponse> generarAuxiliares(
            Long empresaId, Long bodegaId, Long sucursalId, java.time.OffsetDateTime fechaDesde, java.time.OffsetDateTime fechaHasta,
            org.springframework.data.domain.Pageable pagina);

    com.exodia.inventario.interfaz.dto.response.PaginaResponse<ValorizacionActualResponse> valorizacionPaginada(
            Long empresaId, Long bodegaId, Long sucursalId, Long productoId, org.springframework.data.domain.Pageable pagina);
}
