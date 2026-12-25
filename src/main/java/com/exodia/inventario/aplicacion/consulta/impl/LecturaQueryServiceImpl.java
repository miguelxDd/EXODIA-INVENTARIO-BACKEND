package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.consulta.LecturaQueryService;
import com.exodia.inventario.aplicacion.consulta.lectura.ResolutorLectura;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LecturaQueryServiceImpl implements LecturaQueryService {

    private final List<ResolutorLectura> resolutores;

    @Override
    public LecturaResponse resolver(Long empresaId, String codigo) {
        String limpio = codigo == null ? "" : codigo.strip();
        if (limpio.isEmpty()) {
            throw new EntidadNoEncontradaException("Lectura", limpio);
        }
        return resolutores.stream()
                .map(r -> r.resolver(empresaId, limpio))
                .flatMap(java.util.Optional::stream)
                .findFirst()
                .orElseThrow(() -> new EntidadNoEncontradaException("Lectura", limpio));
    }
}
