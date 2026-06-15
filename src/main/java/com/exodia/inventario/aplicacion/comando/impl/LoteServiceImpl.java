package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.LoteService;
import com.exodia.inventario.domain.enums.EstadoLote;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.excepcion.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.peticion.ActualizarLoteRequest;
import com.exodia.inventario.interfaz.dto.respuesta.LoteResponse;
import com.exodia.inventario.interfaz.mapeador.LoteMapeador;
import com.exodia.inventario.repositorio.catalogo.EmpresaRepository;
import com.exodia.inventario.repositorio.contenedor.LoteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoteServiceImpl implements LoteService {

    private final LoteRepository loteRepository;
    private final EmpresaRepository empresaRepository;
    private final LoteMapeador loteMapeador;

    @Override
    @Transactional
    public Lote buscarOCrear(Long empresaId, Long productoId, String numeroLote,
                             LocalDate fechaVencimiento, Long proveedorId) {
        return loteRepository.findByEmpresaIdAndNumeroLoteAndProductoId(empresaId, numeroLote, productoId)
                .orElseGet(() -> {
                    Empresa empresa = empresaRepository.findById(empresaId)
                            .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

                    Lote nuevo = Lote.builder()
                            .empresa(empresa)
                            .numeroLote(numeroLote)
                            .productoId(productoId)
                            .fechaVencimiento(fechaVencimiento)
                            .proveedorId(proveedorId)
                            .build();

                    nuevo = loteRepository.save(nuevo);
                    log.info("Lote {} creado para producto {} empresa {}", numeroLote, productoId, empresaId);
                    return nuevo;
                });
    }

    @Override
    @Transactional
    public LoteResponse actualizarEstado(Long id, ActualizarLoteRequest request) {
        Lote lote = loteRepository.findById(id)
                .orElseThrow(() -> new EntidadNoEncontradaException("Lote", id));

        if (request.estado() != null) {
            lote.setEstado(EstadoLote.valueOf(request.estado()));
        }
        if (request.notas() != null) {
            lote.setNotas(request.notas());
        }

        lote = loteRepository.save(lote);
        log.info("Lote {} actualizado: estado={}, notas={}", id, request.estado(), request.notas() != null);
        return loteMapeador.toResponse(lote);
    }
}
