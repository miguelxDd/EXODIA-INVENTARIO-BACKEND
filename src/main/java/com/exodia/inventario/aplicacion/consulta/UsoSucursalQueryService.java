package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.UsoSucursalResponse;

public interface UsoSucursalQueryService {

    UsoSucursalResponse consultar(Long empresaId, Long sucursalId);
}
