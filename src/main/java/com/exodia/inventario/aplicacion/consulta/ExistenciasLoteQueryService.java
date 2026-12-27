package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.aplicacion.consulta.ExistenciasAlcanceQueryService.Pagina;
import com.exodia.inventario.interfaz.dto.response.ExistenciasPorLoteResponse;
import com.exodia.inventario.interfaz.dto.response.LoteContenedorResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.repository.projection.FiltroPorLote;

public interface ExistenciasLoteQueryService {

    ExistenciasPorLoteResponse porLote(Long empresaId, FiltroPorLote filtro, Pagina pagina);

    PaginaResponse<LoteContenedorResponse> contenedores(Long empresaId, Long loteId, Long bodegaId,
                                                        boolean incluirAgotados, Pagina pagina);
}
