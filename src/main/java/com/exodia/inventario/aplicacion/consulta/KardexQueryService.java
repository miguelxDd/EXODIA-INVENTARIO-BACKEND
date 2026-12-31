package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.repository.projection.FiltroKardex;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;


public interface KardexQueryService {

    Page<Operacion> consultarKardex(Long empresaId, FiltroKardex filtro, Long sucursalId, Pageable pageable);
}
