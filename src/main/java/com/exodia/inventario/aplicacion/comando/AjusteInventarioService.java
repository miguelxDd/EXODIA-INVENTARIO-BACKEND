package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearAjusteRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AjusteInventarioService {

    AjusteResponse crear(Long empresaId, CrearAjusteRequest request);

    AjusteResponse obtenerPorId(Long empresaId, Long ajusteId);

    Page<AjusteResponse> listarPorEmpresa(Long empresaId,
            com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest filtro, Pageable pageable);
}
