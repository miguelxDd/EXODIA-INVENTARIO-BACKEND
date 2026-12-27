package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.enums.TipoEtiquetado;
import com.exodia.inventario.interfaz.dto.request.ReemplazarEtiquetaRequest;
import com.exodia.inventario.interfaz.dto.response.EtiquetaReemplazoResponse;

import java.util.List;

public interface ReemplazoEtiquetaService {

    EtiquetaReemplazoResponse reemplazar(Long empresaId, TipoEtiquetado tipo, Long id,
                                         ReemplazarEtiquetaRequest request);

    List<EtiquetaReemplazoResponse> historial(Long empresaId, TipoEtiquetado tipo, Long id);
}
