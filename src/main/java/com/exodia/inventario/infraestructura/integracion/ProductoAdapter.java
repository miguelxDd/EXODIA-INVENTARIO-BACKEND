package com.exodia.inventario.infraestructura.integracion;

import java.util.List;
import java.util.Set;

public interface ProductoAdapter {
    void verificar(Long empresaId, List<Referencia> lineas, Set<Long> proveedores);

    default void verificarProducto(Long empresaId, Long productoId, Long unidadId) {
        verificar(empresaId, List.of(new Referencia(productoId, unidadId)), Set.of());
    }

    record Referencia(Long productoId, Long unidadId, boolean recepcion, boolean tieneLote, boolean tieneVencimiento) {
        public Referencia(Long productoId, Long unidadId) {
            this(productoId, unidadId, false, false, false);
        }
    }
}
