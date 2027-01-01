package com.exodia.inventario.infraestructura.integracion;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface ComprasAdapter {

    OrdenCompra consultarOrden(Long empresaId, Long ordenCompraId);

    /** Los productos de la orden que deben entrar en cuarentena hasta que Compras los acepte. */
    default Set<Long> productosEnInspeccion(Long empresaId, Long ordenCompraId) {
        return Set.of();
    }

    /** La recepción ya quedó guardada en Inventario. */
    void confirmarRecepcion(Long empresaId, Long ordenCompraId, String claveComando);

    /** Idempotente por {@code claveComando}. Devuelve por producto el costo de entrada que fija Compras. */
    Map<Long, BigDecimal> registrarRecepcion(Long empresaId, Long ordenCompraId, String claveComando,
                            Long proveedorId, Long bodegaId, List<LineaRecepcionCompra> lineas);

    List<String> ordenesAbiertas(Long empresaId, Long bodegaId);

    List<Devolucion> devolucionesPorDespachar(Long empresaId);

    Devolucion devolucion(Long empresaId, Long id);

    /** Va dentro de la transacción que descuenta el stock: si Compras no la acepta, no hay salida. */
    void despacharDevolucion(Long empresaId, Long id, String claveComando, Map<Long, BigDecimal> costos);

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    record Devolucion(Long id, String numero, String ordenNumero, Long proveedorId, Long bodegaId, String motivo,
                      String estado, List<LineaDevolucion> lineas) {}

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    record LineaDevolucion(Long productoId, Long unidadBaseId, BigDecimal cantidad) {}

    record OrdenCompra(Long id, Long proveedorId, String estado, List<LineaOrden> lineas, String numero,
                       Long bodegaDestinoId) {
        public OrdenCompra(Long id, Long proveedorId, String estado, List<LineaOrden> lineas) {
            this(id, proveedorId, estado, lineas, null, null);
        }

        public OrdenCompra(Long id, Long proveedorId, String estado, List<LineaOrden> lineas, String numero) {
            this(id, proveedorId, estado, lineas, numero, null);
        }

        public boolean admiteRecepciones() {
            return "APROBADA".equals(estado) || "PARCIAL".equals(estado);
        }
    }

    /** En unidad base; {@code unidadBaseId} es nulo en órdenes anteriores a las presentaciones. */
    record LineaOrden(Long productoId, BigDecimal saldoBase, BigDecimal precioBase, Long unidadBaseId) {
        public LineaOrden(Long productoId, BigDecimal saldoBase, BigDecimal precioBase) {
            this(productoId, saldoBase, precioBase, null);
        }

        public LineaOrden(Long productoId, BigDecimal saldoBase) {
            this(productoId, saldoBase, null, null);
        }
    }

    record LineaRecepcionCompra(Long productoId, BigDecimal cantidad) {}
}
