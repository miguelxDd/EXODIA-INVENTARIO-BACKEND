package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.aplicacion.acceso.AlcanceBodegas;
import com.exodia.inventario.interfaz.dto.response.BodegaPendienteResponse;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SucursalPendienteQueryService {

    private final BodegaRepository bodegas;
    private final AlcanceBodegas alcance;

    @Transactional(readOnly = true)
    public List<BodegaPendienteResponse> pendientes(Long empresaId) {
        alcance.exigirTodaLaEmpresa();
        return bodegas.findByEmpresaIdAndSucursalIdIsNullOrderByCodigo(empresaId).stream()
                .map(b -> new BodegaPendienteResponse(b.getId(), b.getCodigo(), b.getNombre(),
                        Boolean.TRUE.equals(b.getActivo())))
                .toList();
    }
}
