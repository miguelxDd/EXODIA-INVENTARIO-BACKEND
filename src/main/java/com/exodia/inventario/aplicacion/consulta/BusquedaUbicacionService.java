package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface BusquedaUbicacionService {

    Page<UbicacionResponse> buscar(Long empresaId, String texto, Long bodegaId, TipoUbicacion tipoUbicacion,
                                   TipoZona tipoZona, Pageable pageable);
}
