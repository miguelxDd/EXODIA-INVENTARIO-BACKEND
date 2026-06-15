package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.consulta.LoteQueryService;
import com.exodia.inventario.domain.enums.EstadoLote;
import com.exodia.inventario.excepcion.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.respuesta.LoteResponse;
import com.exodia.inventario.interfaz.mapeador.LoteMapeador;
import com.exodia.inventario.repositorio.contenedor.LoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoteQueryServiceImpl implements LoteQueryService {

    private final LoteRepository loteRepository;
    private final LoteMapeador loteMapeador;

    @Override
    public List<LoteResponse> listarPorEmpresa(Long empresaId) {
        return loteMapeador.toResponseList(loteRepository.findByEmpresaId(empresaId));
    }

    @Override
    public LoteResponse obtenerPorId(Long id) {
        return loteRepository.findById(id)
                .map(loteMapeador::toResponse)
                .orElseThrow(() -> new EntidadNoEncontradaException("Lote", id));
    }

    @Override
    public List<LoteResponse> listarPorProducto(Long empresaId, Long productoId) {
        return loteMapeador.toResponseList(
                loteRepository.findByEmpresaIdAndProductoId(empresaId, productoId)
        );
    }

    @Override
    public List<LoteResponse> listarPorVencer(Long empresaId, int dias) {
        LocalDate fechaLimite = LocalDate.now().plusDays(dias);
        List<EstadoLote> excluidos = List.of(EstadoLote.VENCIDO, EstadoLote.CONSUMIDO);
        return loteMapeador.toResponseList(
                loteRepository.findPorVencer(empresaId, fechaLimite, excluidos)
        );
    }
}
