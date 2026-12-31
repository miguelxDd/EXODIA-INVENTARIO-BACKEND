package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.response.RecepcionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface RecepcionService {

    String COMANDO = "RECEPCION";

    RecepcionResponse crear(Long empresaId, String claveComando, CrearRecepcionRequest request);

    RecepcionResponse obtenerPorId(Long empresaId, Long recepcionId);

    Page<RecepcionResponse> listarPorEmpresa(Long empresaId,
            com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest filtro, Pageable pageable);
}
