package com.exodia.inventario.repository;

import java.util.Set;
import com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Un mismo filtro para todas las listas de documentos; cada una dice dónde están su número y su estado. */
public final class FiltrosDocumento {

    private FiltrosDocumento() {
    }

    public record Campos(String numero, String fecha, Function<Root<?>, Path<String>> estado, List<String> bodegas) {
    }

    public static <T> Specification<T> de(Long empresaId, FiltroDocumentoRequest f, Campos campos,
                                          Set<Long> visibles) {
        return (raiz, consulta, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(raiz.get("empresa").get("id"), empresaId));
            if (f.estado() != null && !f.estado().isEmpty()) {
                p.add(campos.estado().apply(raiz)
                        .in(f.estado().stream().map(e -> e.toUpperCase(Locale.ROOT)).toList()));
            }
            if (!visibles.isEmpty()) {
                p.add(cb.or(campos.bodegas().stream()
                        .map(b -> raiz.get(b).get("id").in(visibles))
                        .toArray(Predicate[]::new)));
            }
            if (f.bodegaId() != null) {
                p.add(cb.or(campos.bodegas().stream()
                        .map(b -> cb.equal(raiz.get(b).get("id"), f.bodegaId()))
                        .toArray(Predicate[]::new)));
            }
            if (f.bodegaOrigenId() != null && campos.bodegas().contains("bodegaOrigen")) {
                p.add(cb.equal(raiz.get("bodegaOrigen").get("id"), f.bodegaOrigenId()));
            }
            if (f.bodegaDestinoId() != null && campos.bodegas().contains("bodegaDestino")) {
                p.add(cb.equal(raiz.get("bodegaDestino").get("id"), f.bodegaDestinoId()));
            }
            fechas(f, raiz.get(campos.fecha()), cb, p);
            if (f.numero() != null && !f.numero().isBlank()) {
                p.add(contiene(cb, raiz.get(campos.numero()), f.numero()));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
    }

    public static Predicate contiene(CriteriaBuilder cb, jakarta.persistence.criteria.Expression<String> campo,
                                     String texto) {
        String patron = "%" + texto.strip().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return cb.like(cb.lower(campo), patron, '\\');
    }

    private static void fechas(FiltroDocumentoRequest f, Path<java.time.OffsetDateTime> fecha, CriteriaBuilder cb,
                               List<Predicate> p) {
        var zona = ZoneId.systemDefault();
        if (f.desde() != null) {
            p.add(cb.greaterThanOrEqualTo(fecha, f.desde().atStartOfDay(zona).toOffsetDateTime()));
        }
        if (f.hasta() != null) {
            p.add(cb.lessThan(fecha, f.hasta().plusDays(1).atStartOfDay(zona).toOffsetDateTime()));
        }
    }

    /** Lo más reciente primero, como siempre se han listado. */
    public static Pageable recientes(Pageable pagina) {
        return PageRequest.of(pagina.getPageNumber(), pagina.getPageSize(),
                Sort.by(Sort.Direction.DESC, "creadoEn", "id"));
    }
}
