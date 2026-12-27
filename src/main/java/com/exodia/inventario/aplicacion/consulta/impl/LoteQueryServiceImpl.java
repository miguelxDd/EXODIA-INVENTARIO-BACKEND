package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.repository.FiltrosDocumento;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import com.exodia.inventario.aplicacion.consulta.LoteQueryService;
import com.exodia.inventario.domain.enums.EstadoLote;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.response.LoteResponse;
import com.exodia.inventario.interfaz.mapper.LoteMapper;
import com.exodia.inventario.repository.contenedor.LoteRepository;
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
    private final LoteMapper loteMapper;

    @Override
    public List<LoteResponse> listarPorEmpresa(Long empresaId) {
        return loteMapper.toResponseList(loteRepository.findByEmpresaId(empresaId));
    }

    @Override
    public LoteResponse obtenerPorId(Long empresaId, Long id) {
        return loteRepository.findByIdAndEmpresaId(id, empresaId)
                .map(loteMapper::toResponse)
                .orElseThrow(() -> new EntidadNoEncontradaException("Lote", id));
    }

    @Override
    public List<LoteResponse> listarPorProducto(Long empresaId, Long productoId) {
        return loteMapper.toResponseList(
                loteRepository.findByEmpresaIdAndProductoId(empresaId, productoId)
        );
    }

    @Override
    public List<LoteResponse> listarPorVencer(Long empresaId, int dias) {
        LocalDate fechaLimite = LocalDate.now().plusDays(dias);
        List<EstadoLote> excluidos = List.of(EstadoLote.VENCIDO, EstadoLote.CONSUMIDO);
        return loteMapper.toResponseList(
                loteRepository.findPorVencer(empresaId, fechaLimite, excluidos)
        );
    }

    @Override
    public Page<LoteResponse> buscar(Long empresaId, String texto, Long productoId, EstadoLote estado,
                                     Pageable pageable) {
        Specification<Lote> filtro = (l, consulta, cb) -> {
            List<Predicate> p = new java.util.ArrayList<>();
            p.add(cb.equal(l.get("empresa").get("id"), empresaId));
            if (productoId != null) p.add(cb.equal(l.get("productoId"), productoId));
            if (estado != null) p.add(cb.equal(l.get("estado"), estado));
            if (texto != null && !texto.isBlank()) p.add(FiltrosDocumento.contiene(cb, l.get("numeroLote"), texto));
            return cb.and(p.toArray(Predicate[]::new));
        };
        return loteRepository.findAll(filtro, FiltrosDocumento.recientes(pageable)).map(loteMapper::toResponse);
    }
}
