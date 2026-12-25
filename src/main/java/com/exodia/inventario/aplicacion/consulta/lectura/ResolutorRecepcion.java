package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.recepcion.RecepcionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(10)
@RequiredArgsConstructor
public class ResolutorRecepcion implements ResolutorLectura {

    private static final String PREFIJO = "REC";

    private final RecepcionRepository repositorio;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        if (!codigo.startsWith(PREFIJO)) {
            return Optional.empty();
        }
        return repositorio.findByEmpresaIdAndNumeroRecepcion(empresaId, codigo)
                .filter(e -> Boolean.TRUE.equals(e.getActivo()))
                .map(e -> new LecturaResponse(TipoLectura.RECEPCION, e.getId(), e.getNumeroRecepcion(),
                        "Recepcion " + e.getNumeroRecepcion(), e.getBodega().getId(), null));
    }
}
