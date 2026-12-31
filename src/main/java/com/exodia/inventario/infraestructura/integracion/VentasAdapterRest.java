package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.aplicacion.consulta.Rotulos;

import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.VentaNoDespachableException;
import com.exodia.sesion.servicio.Credencial;
import com.exodia.sesion.cliente.ClienteInterno;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.correlacion.Correlacion;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.exodia.inventario.exception.OperacionInvalidaException;
import java.util.TreeSet;

@Component
@ConditionalOnProperty(name = "inventario.ventas.adaptador", havingValue = "rest", matchIfMissing = true)
public class VentasAdapterRest implements VentasAdapter {
    private static final String ADMITE_DESPACHO = "CONFIRMADA";
    private static final String RECIBIR = "ventas.devolucion.recibir";
    private final ClienteInterno ventas;

    private final Rotulos rotulos;

    private final BodegaRepository bodegas;

    public VentasAdapterRest(ClientesInternos clientes, Rotulos rotulos, BodegaRepository bodegas) {
        this.bodegas = bodegas;
        this.rotulos = rotulos;
        ventas = clientes.para("ventas");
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
                    + " se despacha desde la bodega " + codigoBodega(empresaId, venta.bodegaId())
                    + ", no desde la " + codigoBodega(empresaId, bodegaId));
        }
        var vendido = new HashMap<Clave, BigDecimal>();
        venta.lineas().stream().flatMap(l -> l.salidas().stream()).forEach(s -> vendido.merge(
                new Clave(s.productoId(), s.unidadId()), s.cantidad(), BigDecimal::add));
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

    @Override
    public Optional<String> recibirDevolucion(Long empresaId, Long ventaId, String referencia,
                                              List<LineaVentaSolicitud> lineas) {
        var cuerpo = new Devolucion(referencia, lineas.stream()
                .map(l -> new Recibido(l.productoId(), l.unidadId(), l.cantidadSolicitada())).toList());
        try {
            var respuesta = ventas.post("/interno/v1/ventas/{id}/devoluciones/recepcion", ventaId)
                    .credencial(Credencial.SERVICIO).acciones(RECIBIR).empresa(empresaId).cuerpo(cuerpo)
                    .ejecutar(DevolucionResponse.class);
            if (!respuesta.exito() || respuesta.datos() == null) {
                throw new FalloRemoto(503, null, null, Correlacion.obtener());
            }
            return respuesta.datos().aplica() ? Optional.of(respuesta.datos().numero()) : Optional.empty();
        } catch (FalloRemoto fallo) {
            // Una referencia que Ventas no conoce no es una venta suya.
            if (fallo.estado() == 404) return Optional.empty();
            if (fallo.estado() == 409) {
                throw new OperacionInvalidaException(fallo.detalle()
                        .orElse("Ventas no admite la devolución de esta venta"));
            }
            throw fallo;
        }
    }

    @Override
    public void confirmarDevolucion(Long empresaId, Long ventaId, String referencia) {
        ventas.post("/interno/v1/ventas/{id}/devoluciones/recepcion/confirmar", ventaId)
                .credencial(Credencial.SERVICIO).acciones(RECIBIR).empresa(empresaId)
                .cuerpo(new Confirmacion(referencia)).ejecutar(ConfirmacionResponse.class);
    }

    private String codigoBodega(Long empresaId, Long bodegaId) {
        return bodegas.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .map(Bodega::getCodigo)
                .orElse("desconocida");
    }

    private static BigDecimal cantidad(Map<Clave, BigDecimal> cantidades, Clave clave) {
        return cantidades.getOrDefault(clave, BigDecimal.ZERO);
    }

    private Venta consultar(Long empresaId, Long ventaId) {
        try {
            var respuesta = ventas.get("/interno/v1/ventas/{id}", ventaId).credencial(Credencial.SERVICIO)
                    .acciones("ventas.venta.consultar").empresa(empresaId).ejecutar(Response.class);
            Venta venta = respuesta.datos();
            if (!respuesta.exito() || venta == null || !ventaId.equals(venta.id()) || venta.estado() == null
                    || venta.bodegaId() == null || venta.lineas() == null || venta.lineas().stream()
                    .flatMap(l -> l.salidas().stream()).anyMatch(Salida::incompleta)) {
                throw new FalloRemoto(503, null, null, Correlacion.obtener());
            }
            return venta;
        } catch (FalloRemoto fallo) {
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
    record Response(boolean exito, Venta datos) {}

    record Devolucion(String referencia, List<Recibido> lineas) {}

    record Recibido(Long productoId, Long unidadId, BigDecimal cantidad) {}

    record Confirmacion(String referencia) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ConfirmacionResponse(boolean exito) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DevolucionResponse(boolean exito, Aplicada datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Aplicada(boolean aplica, String numero) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Venta(Long id, String numero, String estado, Long bodegaId, List<Linea> lineas) {
        String etiqueta() {
            return numero != null ? numero : String.valueOf(id);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Linea(Long productoId, Long unidadId, BigDecimal cantidad, Long unidadBaseId, BigDecimal cantidadBase,
                 List<Componente> componentes) {

        // Un kit confirmado sale por sus componentes; sin unidad base es una venta anterior a las presentaciones.
        List<Salida> salidas() {
            if (componentes != null && !componentes.isEmpty()) {
                return componentes.stream().map(c -> Salida.de(c.productoId(), c.unidadBaseId(), c.cantidadBase(),
                        c.unidadId(), c.cantidad())).toList();
            }
            return List.of(Salida.de(productoId, unidadBaseId, cantidadBase, unidadId, cantidad));
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Componente(Long productoId, Long unidadBaseId, BigDecimal cantidadBase, Long unidadId,
                      BigDecimal cantidad) {}

    record Salida(Long productoId, Long unidadId, BigDecimal cantidad) {
        static Salida de(Long productoId, Long unidadBaseId, BigDecimal cantidadBase, Long unidadId,
                         BigDecimal cantidad) {
            return unidadBaseId != null && cantidadBase != null ? new Salida(productoId, unidadBaseId, cantidadBase)
                    : new Salida(productoId, unidadId, cantidad);
        }

        boolean incompleta() {
            return productoId == null || unidadId == null || cantidad == null;
        }
    }
}
