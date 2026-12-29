package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.consulta.BusquedaUbicacionService;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;
import com.exodia.inventario.interfaz.mapper.UbicacionMapper;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class BusquedaUbicacionServiceImpl implements BusquedaUbicacionService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final UbicacionRepository ubicaciones;
    private final UbicacionMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public Page<UbicacionResponse> buscar(Long empresaId, String texto, Long bodegaId, TipoUbicacion tipoUbicacion,
                                          TipoZona tipoZona, Pageable pageable) {
        var visibles = alcanceBodegas.visibles(empresaId);
        Specification<Ubicacion> filtro = (u, consulta, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            var bodega = u.join("bodega");
            condiciones.add(cb.equal(bodega.get("empresa").get("id"), empresaId));
            condiciones.add(cb.isTrue(u.get("activo")));
            condiciones.add(cb.isTrue(bodega.get("activo")));
            if (!visibles.isEmpty()) condiciones.add(bodega.get("id").in(visibles));
            if (bodegaId != null) condiciones.add(cb.equal(bodega.get("id"), bodegaId));
            if (tipoUbicacion != null) condiciones.add(cb.equal(u.get("tipoUbicacion"), tipoUbicacion));
            if (tipoZona != null) condiciones.add(cb.equal(u.get("tipoZona"), tipoZona));
            if (texto != null && !texto.isBlank()) {
                String patron = "%" + texto.strip().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                var nodo = u.join("nodo", JoinType.LEFT);
                condiciones.add(cb.or(Stream.of(u.<String>get("codigo"), u.<String>get("nombre"),
                                u.<String>get("codigoBarras"), nodo.<String>get("codigo"), nodo.<String>get("nombre"))
                        .map(campo -> cb.like(cb.lower(campo), patron, '\\'))
                        .toArray(Predicate[]::new)));
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
        return ubicaciones.findAll(filtro, pageable).map(mapper::toResponse);
    }
}
