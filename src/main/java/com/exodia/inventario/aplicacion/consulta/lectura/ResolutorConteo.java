package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.conteo.ConteoFisicoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(40)
@RequiredArgsConstructor
public class ResolutorConteo implements ResolutorLectura {

    private static final String PREFIJO = "CNT";

    private final ConteoFisicoRepository repositorio;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        if (!codigo.startsWith(PREFIJO)) {
            return Optional.empty();
        }
        return repositorio.findByEmpresaIdAndNumeroConteo(empresaId, codigo)
                .filter(e -> Boolean.TRUE.equals(e.getActivo()))
                .map(e -> new LecturaResponse(TipoLectura.CONTEO, e.getId(), e.getNumeroConteo(),
                        "Conteo fisico " + e.getNumeroConteo(), e.getBodega().getId(), null));
    }
}
