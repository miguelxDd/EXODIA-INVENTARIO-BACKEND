package com.exodia.inventario.repository.contenedor;

import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.repository.projection.FiltroKardex;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class EspecificacionKardex {

    private EspecificacionKardex() {
    }

    public static Specification<Operacion> de(Long empresaId, FiltroKardex f) {
        return (operacion, consulta, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            condiciones.add(cb.equal(operacion.get("empresa").get("id"), empresaId));
            condiciones.add(cb.isTrue(operacion.get("activo")));
            if (f.contenedorId() != null) {
                condiciones.add(cb.equal(operacion.get("contenedor").get("id"), f.contenedorId()));
            }
            if (f.codigoBarras() != null) condiciones.add(cb.equal(operacion.get("codigoBarras"), f.codigoBarras()));
            if (f.productoIds() != null && !f.productoIds().isEmpty()) {
                condiciones.add(operacion.get("productoId").in(f.productoIds()));
            }
            if (f.bodegaIds() != null && !f.bodegaIds().isEmpty()) {
                condiciones.add(operacion.get("bodega").get("id").in(f.bodegaIds()));
            }
            if (f.ubicacionId() != null) {
                condiciones.add(cb.equal(operacion.get("ubicacion").get("id"), f.ubicacionId()));
            }
            if (f.proveedorId() != null) condiciones.add(cb.equal(operacion.get("proveedorId"), f.proveedorId()));
            if (f.numeroLote() != null) condiciones.add(cb.equal(operacion.get("numeroLote"), f.numeroLote()));
            if (f.tipos() != null && !f.tipos().isEmpty()) {
                condiciones.add(operacion.get("tipoOperacion").get("codigo").in(f.tipos()));
            }
            if (f.desde() != null) {
                condiciones.add(cb.greaterThanOrEqualTo(operacion.get("fechaOperacion"), f.desde()));
            }
            if (f.hasta() != null) condiciones.add(cb.lessThanOrEqualTo(operacion.get("fechaOperacion"), f.hasta()));
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
    }
}
