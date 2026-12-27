package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.aplicacion.consulta.Rotulos;

import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.VentaNoDespachableException;
import com.exodia.sesion.ClienteErp;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Consulta la venta en Ventas con la sesión del usuario. */
@Component
@ConditionalOnProperty(name = "inventario.ventas.adaptador", havingValue = "rest", matchIfMissing = true)
public class VentasAdapterRest implements VentasAdapter {
    private static final String ADMITE_DESPACHO = "CONFIRMADA";
    private final ClienteErp ventas;

    private final Rotulos rotulos;

    public VentasAdapterRest(Environment entorno, Rotulos rotulos) {
        this.rotulos = rotulos;
        ventas = new ClienteErp(entorno, "VENTAS_BASE_URL", 8086);
    }

    @Override
    public void validarPedidoDespachable(Long empresaId, Long ventaId, Long bodegaId,
                                         List<LineaVentaSolicitud> lineas) {
        validar(empresaId, ventaId, bodegaId, lineas);
    }

    @Override
    public void validarVentaFacturada(Long empresaId, Long ventaId, Long bodegaId,
                                      List<LineaVentaSolicitud> lineas) {
        validar(empresaId, ventaId, bodegaId, lineas);
    }

    private void validar(Long empresaId, Long ventaId, Long bodegaId, List<LineaVentaSolicitud> pedidas) {
        Venta venta = consultar(empresaId, ventaId);
        if (!ADMITE_DESPACHO.equals(venta.estado())) {
            throw new VentaNoDespachableException("La venta " + venta.etiqueta() + " está en estado "
                    + venta.estado() + " y solo se despacha una venta " + ADMITE_DESPACHO);
        }
        if (!venta.bodegaId().equals(bodegaId)) {
            throw new VentaNoDespachableException("La venta " + venta.etiqueta()
                    + " se despacha desde la bodega " + venta.bodegaId() + ", no desde la " + bodegaId);
        }
        var vendido = new HashMap<Clave, BigDecimal>();
        venta.lineas().forEach(l -> vendido.merge(new Clave(l.productoId(), l.unidadId()), l.cantidad(),
                BigDecimal::add));
        var pedido = new HashMap<Clave, BigDecimal>();
        pedidas.forEach(l -> pedido.merge(new Clave(l.productoId(), l.unidadId()), l.cantidadSolicitada(),
                BigDecimal::add));
        var claves = new TreeSet<Clave>(vendido.keySet());
        claves.addAll(pedido.keySet());
        for (Clave clave : claves) {
            BigDecimal enVenta = cantidad(vendido, clave);
            BigDecimal enSalida = cantidad(pedido, clave);
            if (enVenta.compareTo(enSalida) != 0) {
                throw new VentaNoDespachableException("La salida no cuadra con la venta " + venta.etiqueta()
                        + ": " + rotulos.producto(empresaId, clave.productoId()) + " en "
                        + rotulos.unidad(empresaId, clave.unidadId())
                        + ", vendido " + enVenta.stripTrailingZeros().toPlainString()
                        + " y pedido " + enSalida.stripTrailingZeros().toPlainString());
            }
        }
    }

    private static BigDecimal cantidad(Map<Clave, BigDecimal> cantidades, Clave clave) {
        return cantidades.getOrDefault(clave, BigDecimal.ZERO);
    }

    private Venta consultar(Long empresaId, Long ventaId) {
        try {
            var respuesta = ventas.consultar(empresaId, "/api/v1/ventas/" + ventaId, Respuesta.class);
            Venta venta = respuesta.datos();
            if (!respuesta.exito() || venta == null || !ventaId.equals(venta.id()) || venta.estado() == null
                    || venta.bodegaId() == null || venta.lineas() == null || venta.lineas().stream().anyMatch(
                    l -> l.productoId() == null || l.unidadId() == null || l.cantidad() == null)) {
                throw new ClienteErp.Fallo(503);
            }
            return venta;
        } catch (ClienteErp.Fallo fallo) {
            if (fallo.estado() == 404) throw new EntidadNoEncontradaException("Venta", ventaId);
            throw fallo;
        }
    }

    private record Clave(Long productoId, Long unidadId) implements Comparable<Clave> {
        @Override
        public int compareTo(Clave otra) {
            int porProducto = productoId.compareTo(otra.productoId);
            return porProducto != 0 ? porProducto : unidadId.compareTo(otra.unidadId);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Respuesta(boolean exito, Venta datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Venta(Long id, String numero, String estado, Long bodegaId, List<Linea> lineas) {
        String etiqueta() {
            return numero != null ? numero : String.valueOf(id);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Linea(Long productoId, Long unidadId, BigDecimal cantidad) {}
}
