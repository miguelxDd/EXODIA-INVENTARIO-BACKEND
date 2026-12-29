package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.comando.HistorialEtiquetas;
import com.exodia.inventario.aplicacion.consulta.LecturaQueryService;
import com.exodia.inventario.aplicacion.consulta.lectura.LectorEscaneo;
import com.exodia.inventario.aplicacion.consulta.lectura.ResolutorLectura;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LecturaQueryServiceImpl implements LecturaQueryService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final List<ResolutorLectura> resolutores;
    private final LectorEscaneo escaneo;
    private final HistorialEtiquetas historial;

    @Override
    public Optional<LecturaResponse> buscar(Long empresaId, String codigo) {
        String limpio = codigo == null ? "" : codigo.strip();
        if (limpio.isEmpty()) {
            return Optional.empty();
        }
        return resolutores.stream()
                .map(r -> r.resolver(empresaId, limpio))
                .flatMap(Optional::stream)
                .findFirst();
    }

    /** Además de los códigos propios, lo que envía un escáner: el enlace de un QR, un SSCC o una lectura GS1. */
    @Override
    public LecturaResponse resolver(Long empresaId, String codigo) {
        var enlazado = escaneo.enlazado(empresaId, codigo);
        historial.exigirVigente(empresaId, enlazado.orElse(codigo));
        var lectura = enlazado.flatMap(propio -> buscar(empresaId, propio))
                .or(() -> buscar(empresaId, codigo))
                .or(() -> escaneo.gs1(empresaId, codigo))
                .orElseThrow(() -> new EntidadNoEncontradaException("Lectura", codigo == null ? "" : codigo.strip()));
        exigirAlcance(empresaId, lectura);
        return lectura;
    }

    private void exigirAlcance(Long empresaId, LecturaResponse lectura) {
        if (lectura.tipo() == TipoLectura.TRANSFERENCIA) {
            alcanceBodegas.exigir(empresaId, RecursoBodega.TRANSFERENCIA, lectura.id());
        } else if (lectura.tipo() == TipoLectura.LOTE) {
            alcanceBodegas.exigir(empresaId, RecursoBodega.LOTE, lectura.id());
        } else if (lectura.bodegaId() != null) {
            alcanceBodegas.exigirBodega(empresaId, lectura.bodegaId());
        }
    }
}
