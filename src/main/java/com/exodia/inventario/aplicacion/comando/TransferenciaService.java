package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearTransferenciaRequest;
import com.exodia.inventario.interfaz.dto.request.RecibirTransferenciaRequest;
import com.exodia.inventario.interfaz.dto.request.TransferenciaLineaRequest;
import com.exodia.inventario.interfaz.dto.response.TransferenciaResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TransferenciaService {

    TransferenciaResponse crear(Long empresaId, CrearTransferenciaRequest request);

    TransferenciaResponse obtenerPorId(Long empresaId, Long transferenciaId);

    Page<TransferenciaResponse> listarPorEmpresa(Long empresaId,
            com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest filtro, Pageable pageable);

    TransferenciaResponse confirmar(Long empresaId, Long transferenciaId, Boolean reservar);

    TransferenciaResponse reemplazarLineas(Long empresaId, Long transferenciaId, List<TransferenciaLineaRequest> lineas);

    TransferenciaResponse despachar(Long empresaId, Long transferenciaId);

    TransferenciaResponse recibir(Long empresaId, Long transferenciaId,
                                   RecibirTransferenciaRequest request);

    TransferenciaResponse cancelar(Long empresaId, Long transferenciaId);
}
