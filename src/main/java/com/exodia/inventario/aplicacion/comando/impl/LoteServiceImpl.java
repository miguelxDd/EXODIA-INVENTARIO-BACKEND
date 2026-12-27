package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.LoteService;
import com.exodia.inventario.domain.enums.EstadoLote;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarLoteRequest;
import com.exodia.inventario.interfaz.dto.response.LoteResponse;
import com.exodia.inventario.interfaz.mapper.LoteMapper;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.contenedor.LoteRepository;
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
    private final LoteMapper loteMapper;
    private final CorreccionLote correccionLote;

    @Override
    @Transactional
    public Lote buscarOCrear(Long empresaId, Long productoId, String numeroLote,
                             LocalDate fechaVencimiento, Long proveedorId) {
        loteRepository.bloquearNumero(empresaId + ":" + productoId + ":" + numeroLote);
        Lote lote = loteRepository.findByEmpresaIdAndNumeroLoteAndProductoId(empresaId, numeroLote, productoId)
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
        return conVencimiento(lote, fechaVencimiento);
    }

    private Lote conVencimiento(Lote lote, LocalDate fechaVencimiento) {
        if (fechaVencimiento == null || fechaVencimiento.equals(lote.getFechaVencimiento())) {
            return lote;
        }
        if (lote.getFechaVencimiento() != null) {
            throw new OperacionInvalidaException("El lote " + lote.getNumeroLote() + " vence el "
                    + lote.getFechaVencimiento() + ", no el " + fechaVencimiento);
        }
        lote.setFechaVencimiento(fechaVencimiento);
        return loteRepository.save(lote);
    }

    @Override
    @Transactional
    public LoteResponse actualizarEstado(Long empresaId, Long id, ActualizarLoteRequest request) {
        Lote lote = loteRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Lote", id));

        if (request.numeroLote() != null || request.fechaVencimiento() != null) {
            correccionLote.corregir(lote, request);
        }
        if (request.estado() != null) {
            lote.setEstado(EstadoLote.valueOf(request.estado()));
        }
        if (request.notas() != null) {
            lote.setNotas(request.notas());
        }

        lote = loteRepository.save(lote);
        log.info("Lote {} actualizado: estado={}, notas={}", id, request.estado(), request.notas() != null);
        return loteMapper.toResponse(lote);
    }
}
