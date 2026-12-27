package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ApartarMermaRequest;
import com.exodia.inventario.interfaz.dto.response.ApartadoMermaResponse;
import com.exodia.inventario.interfaz.dto.response.EvaluacionMermaResponse;

import java.util.List;

public interface ApartadoMermaService {

    ApartadoMermaResponse apartar(Long empresaId, ApartarMermaRequest request);

    List<ApartadoMermaResponse> pendientes(Long empresaId, Long bodegaId);

    EvaluacionMermaResponse evaluar(Long empresaId, Long contenedorId, String codigoBarras);
}
