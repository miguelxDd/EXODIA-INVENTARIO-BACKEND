package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.sesion.FechaNegocio;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import java.util.Set;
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

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final LoteRepository loteRepository;
    private final LoteMapper loteMapper;

    @Override
    public LoteResponse obtenerPorId(Long empresaId, Long id) {
        return loteRepository.findByIdAndEmpresaId(id, empresaId)
                .map(loteMapper::toResponse)
                .orElseThrow(() -> new EntidadNoEncontradaException("Lote", id));
    }

    @Override
    public List<LoteResponse> listarPorProducto(Long empresaId, Long productoId) {
        Specification<Lote> delProducto = (l, consulta, cb) -> cb.and(
                cb.equal(l.get("empresa").get("id"), empresaId), cb.equal(l.get("productoId"), productoId));
        return loteMapper.toResponseList(
                loteRepository.findAll(delProducto.and(aLaVista(alcanceBodegas.visibles(empresaId)))));
    }

    @Override
    public List<LoteResponse> listarPorVencer(Long empresaId, int dias) {
        LocalDate fechaLimite = FechaNegocio.hoy().plusDays(dias);
        List<EstadoLote> excluidos = List.of(EstadoLote.VENCIDO, EstadoLote.CONSUMIDO);
        var visibles = alcanceBodegas.visibles(empresaId);
        if (visibles.isEmpty()) {
            return loteMapper.toResponseList(loteRepository.findPorVencer(empresaId, fechaLimite, excluidos));
        }
        Specification<Lote> porVencer = (l, consulta, cb) -> cb.and(cb.equal(l.get("empresa").get("id"), empresaId),
                cb.lessThanOrEqualTo(l.get("fechaVencimiento"), fechaLimite), cb.not(l.get("estado").in(excluidos)));
        return loteMapper.toResponseList(loteRepository.findAll(porVencer.and(aLaVista(visibles)),
                org.springframework.data.domain.Sort.by("fechaVencimiento")));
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
        return loteRepository.findAll(filtro.and(aLaVista(alcanceBodegas.visibles(empresaId))),
                        FiltrosDocumento.recientes(pageable)).map(loteMapper::toResponse);
    }

    /** Con existencia en alguna bodega visible, o sin ningún contenedor todavía. */
    private static Specification<Lote> aLaVista(Set<Long> visibles) {
        return (lote, consulta, cb) -> {
            if (visibles.isEmpty()) return cb.conjunction();
            var propios = consulta.subquery(Long.class);
            var c = propios.from(Contenedor.class);
            propios.select(c.get("id")).where(cb.equal(c.get("lote"), lote),
                    c.get("bodega").get("id").in(visibles));
            var cualquiera = consulta.subquery(Long.class);
            var otro = cualquiera.from(Contenedor.class);
            cualquiera.select(otro.get("id")).where(cb.equal(otro.get("lote"), lote));
            return cb.or(cb.exists(propios), cb.not(cb.exists(cualquiera)));
        };
    }
}
