package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.modelo.ajuste.MotivoAjuste;
import com.exodia.inventario.interfaz.dto.request.ActualizarMotivoAjusteRequest;
import com.exodia.inventario.interfaz.dto.request.CrearMotivoAjusteRequest;
import com.exodia.inventario.interfaz.dto.response.MotivoAjusteResponse;

import java.util.List;

public interface MotivoAjusteService {

    MotivoAjusteResponse crear(Long empresaId, CrearMotivoAjusteRequest request);

    List<MotivoAjusteResponse> listar(Long empresaId, boolean incluirInactivos);

    com.exodia.inventario.interfaz.dto.response.MotivoAjusteResponse reactivar(Long empresaId, Long id);

    MotivoAjusteResponse obtener(Long empresaId, Long id);

    MotivoAjusteResponse actualizar(Long empresaId, Long id, ActualizarMotivoAjusteRequest request);

    void desactivar(Long empresaId, Long id);

    /** El motivo activo de la empresa, o null si no se indica ninguno. */
    MotivoAjuste exigir(Long empresaId, Long id);
}
