package com.exodia.inventario.infraestructura.integracion;

import java.util.Optional;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface ProductoAdapter {
    void verificar(Long empresaId, List<Referencia> lineas, Set<Long> proveedores);

    default void verificarProducto(Long empresaId, Long productoId, Long unidadId) {
        verificar(empresaId, List.of(new Referencia(productoId, unidadId)), Set.of());
    }

    /** Datos para mostrar; vacío si Catálogo no responde, porque nunca condiciona una operación. */
    default Map<Long, Ficha> describir(Long empresaId, Set<Long> productoIds) {
        return Map.of();
    }

    default Long unidadBase(Long empresaId, Long productoId) {
        throw new com.exodia.sesion.cliente.FalloRemoto(503, null, null,
                com.exodia.sesion.correlacion.Correlacion.obtener());
    }

    /** GTIN-14 del producto en Catálogo; vacío si no tiene. */
    default Optional<String> gtin(Long empresaId, Long productoId) {
        return Optional.empty();
    }

    /** Producto, o presentación suya, que Catálogo identifica con ese código. */
    default Optional<Identificado> porCodigo(Long empresaId, String codigo) {
        return Optional.empty();
    }

    record Ficha(String sku, String nombre) {
    }

    record Identificado(Long productoId, String sku, String nombre, Long presentacionId) {
    }

    record Referencia(Long productoId, Long unidadId, boolean recepcion, boolean tieneLote, boolean tieneVencimiento,
                      boolean salidaPorVenta) {
        public Referencia(Long productoId, Long unidadId) {
            this(productoId, unidadId, false, false, false, false);
        }

        public Referencia(Long productoId, Long unidadId, boolean recepcion, boolean tieneLote,
                          boolean tieneVencimiento) {
            this(productoId, unidadId, recepcion, tieneLote, tieneVencimiento, false);
        }

        public static Referencia deSalida(Long productoId, Long unidadId) {
            return new Referencia(productoId, unidadId, false, false, false, true);
        }
    }
}
