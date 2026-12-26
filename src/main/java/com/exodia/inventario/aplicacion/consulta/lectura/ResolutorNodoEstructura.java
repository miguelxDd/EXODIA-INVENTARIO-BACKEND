package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.servicio.RutaEstructura;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import lombok.RequiredArgsConstructor;

import java.util.Optional;

@RequiredArgsConstructor
public class ResolutorNodoEstructura implements ResolutorLectura {

    private final TipoNodo tipo;
    private final NodoEstructuraRepository repositorio;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        return repositorio.findByEmpresaIdAndCodigoBarrasAndTipo(empresaId, codigo, tipo)
                .filter(n -> Boolean.TRUE.equals(n.getActivo()))
                .map(n -> new LecturaResponse(tipo.getLectura(), n.getId(), n.getCodigoBarras(),
                        RutaEstructura.legible(n), n.getBodega().getId(), null));
    }
}
