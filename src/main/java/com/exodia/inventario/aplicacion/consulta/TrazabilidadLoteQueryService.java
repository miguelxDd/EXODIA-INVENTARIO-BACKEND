package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.TrazabilidadLoteResponse;

public interface TrazabilidadLoteQueryService {

    TrazabilidadLoteResponse consultar(Long empresaId, Long loteId, ExistenciasAlcanceQueryService.Pagina movimientos);
}
