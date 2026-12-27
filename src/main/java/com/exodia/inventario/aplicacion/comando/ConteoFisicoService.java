package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearConteoAlcanceRequest;
import com.exodia.inventario.interfaz.dto.request.CrearConteoFisicoRequest;
import com.exodia.inventario.interfaz.dto.request.RegistrarConteoLineaRequest;
import com.exodia.inventario.interfaz.dto.response.ConteoFisicoResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ConteoFisicoService {

    ConteoFisicoResponse crear(Long empresaId, CrearConteoFisicoRequest request);

    ConteoFisicoResponse crearPorAlcance(Long empresaId, CrearConteoAlcanceRequest request);

    ConteoFisicoResponse registrarLinea(Long empresaId, Long conteoId, RegistrarConteoLineaRequest request);

    ConteoFisicoResponse aplicar(Long empresaId, Long conteoId);

    ConteoFisicoResponse obtenerPorId(Long empresaId, Long conteoId);

    Page<ConteoFisicoResponse> listarPorEmpresa(Long empresaId,
            com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest filtro, Pageable pageable);

    ConteoFisicoResponse cancelar(Long empresaId, Long conteoId);
}
