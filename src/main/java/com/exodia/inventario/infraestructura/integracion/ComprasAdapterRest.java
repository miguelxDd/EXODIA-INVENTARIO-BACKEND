package com.exodia.inventario.infraestructura.integracion;

import com.exodia.sesion.servicio.Credencial;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.RecepcionRechazadaException;
import com.exodia.sesion.cliente.ClienteInterno;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.correlacion.Correlacion;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ComprasAdapterRest implements ComprasAdapter {
    private static final String RUTA = "/interno/v1/ordenes-compra/{id}";
    private static final String DEVOLUCIONES = "/interno/v1/devoluciones-proveedor";
    private static final String DESPACHAR = "compras.devolucion.despachar";
    private final ClienteInterno compras;

    public ComprasAdapterRest(ClientesInternos clientes) {
        compras = clientes.para("compras");
    }

    @Override
    public OrdenCompra consultarOrden(Long empresaId, Long ordenCompraId) {
        try {
            var respuesta = compras.get(RUTA, ordenCompraId).credencial(Credencial.SERVICIO)
                    .acciones("compras.orden.consultar").empresa(empresaId).ejecutar(OrdenResponse.class);
            var orden = respuesta.datos();
            if (!respuesta.exito() || orden == null || orden.id() == null || orden.proveedorId() == null
                    || orden.estado() == null || orden.lineas() == null) throw noDisponible();
            return new OrdenCompra(orden.id(), orden.proveedorId(), orden.estado(), orden.lineas().stream()
                    .map(Linea::enBase).toList(), orden.numero());
        } catch (FalloRemoto fallo) {
            throw traducir(fallo, ordenCompraId);
        }
    }

    @Override
    public Set<Long> productosEnInspeccion(Long empresaId, Long ordenCompraId) {
        try {
            var respuesta = compras.get(RUTA + "/inspeccion", ordenCompraId).credencial(Credencial.SERVICIO)
                    .acciones("compras.orden.consultar").empresa(empresaId).ejecutar(InspeccionResponse.class);
            if (!respuesta.exito() || respuesta.datos() == null || respuesta.datos().productos() == null) {
                throw noDisponible();
            }
            return respuesta.datos().productos();
        } catch (FalloRemoto fallo) {
            throw traducir(fallo, ordenCompraId);
        }
    }

    @Override
    public Map<Long, BigDecimal> registrarRecepcion(Long empresaId, Long ordenCompraId, String claveComando,
                                   Long proveedorId, Long bodegaId, List<LineaRecepcionCompra> lineas) {
        var cuerpo = new Recepcion(lineas, proveedorId, derivar("inv:", claveComando), bodegaId);
        try {
            var respuesta = compras.post(RUTA + "/recepciones", ordenCompraId).credencial(Credencial.SERVICIO)
                    .acciones("compras.recepcion.registrar").empresa(empresaId)
                    .idempotencia(derivar("inv-rec:", claveComando)).cuerpo(cuerpo).ejecutar(RecepcionResponse.class);
            var datos = respuesta.datos();
            if (!respuesta.exito() || datos == null || datos.id() == null || datos.lineas() == null) {
                throw noDisponible();
            }
            var importes = datos.lineas().stream().filter(l -> l.costoImporte() != null)
                    .collect(Collectors.toMap(LineaRegistrada::productoId, LineaRegistrada::costoImporte));
            if (!lineas.stream().allMatch(l -> importes.containsKey(l.productoId()))) throw noDisponible();
            return importes;
        } catch (FalloRemoto fallo) {
            throw traducir(fallo, ordenCompraId);
        }
    }

    @Override
    public void confirmarRecepcion(Long empresaId, Long ordenCompraId, String claveComando) {
        compras.post(RUTA + "/recepciones/confirmar", ordenCompraId).credencial(Credencial.SERVICIO)
                .acciones("compras.recepcion.registrar").empresa(empresaId)
                .cuerpo(new Confirmacion(derivar("inv:", claveComando))).ejecutar(ConfirmacionResponse.class);
    }

    @Override
    public List<String> ordenesAbiertas(Long empresaId, Long bodegaId) {
        var respuesta = compras.get("/interno/v1/ordenes-compra/uso-bodega/{id}", bodegaId)
                .credencial(Credencial.SERVICIO).acciones("compras.orden.consultar").empresa(empresaId)
                .ejecutar(UsoResponse.class);
        if (!respuesta.exito() || respuesta.datos() == null || respuesta.datos().ordenes() == null) {
            throw noDisponible();
        }
        return respuesta.datos().ordenes();
    }

    @Override
    public List<Devolucion> devolucionesPorDespachar(Long empresaId) {
        var respuesta = compras.get(DEVOLUCIONES).credencial(Credencial.SERVICIO)
                .acciones(DESPACHAR).empresa(empresaId).ejecutar(DevolucionesResponse.class);
        if (!respuesta.exito() || respuesta.datos() == null) throw noDisponible();
        return respuesta.datos();
    }

    @Override
    public Devolucion devolucion(Long empresaId, Long id) {
        try {
            var respuesta = compras.get(DEVOLUCIONES + "/{id}", id).credencial(Credencial.SERVICIO)
                    .acciones(DESPACHAR).empresa(empresaId).ejecutar(DevolucionResponse.class);
            if (!respuesta.exito() || respuesta.datos() == null || respuesta.datos().lineas() == null) {
                throw noDisponible();
            }
            return respuesta.datos();
        } catch (FalloRemoto fallo) {
            if (fallo.estado() == 404) throw new EntidadNoEncontradaException("Devolución a proveedor", id);
            throw fallo;
        }
    }

    @Override
    public void despacharDevolucion(Long empresaId, Long id, String claveComando, Map<Long, BigDecimal> costos) {
        var cuerpo = new Despacho(derivar("inv:", claveComando), costos.entrySet().stream()
                .map(c -> new CostoProducto(c.getKey(), c.getValue())).toList());
        try {
            var respuesta = compras.post(DEVOLUCIONES + "/{id}/despacho", id).credencial(Credencial.SERVICIO)
                    .acciones(DESPACHAR).empresa(empresaId).cuerpo(cuerpo).ejecutar(DevolucionResponse.class);
            if (!respuesta.exito()) throw noDisponible();
        } catch (FalloRemoto fallo) {
            if (fallo.estado() == 409) {
                throw new OperacionInvalidaException("Compras rechazó el despacho: "
                        + fallo.detalle().orElse("la devolución ya no está pendiente"));
            }
            throw fallo;
        }
    }

    private static FalloRemoto noDisponible() {
        return new FalloRemoto(503, null, null, Correlacion.obtener());
    }

    /** Mantiene la clave legible cuando cabe en el contrato de Compras y usa un hash cuando no. */
    public static String derivar(String prefijo, String clave) {
        if (clave.matches("[A-Za-z0-9:._-]+") && prefijo.length() + clave.length() <= 128) return prefijo + clave;
        try {
            return prefijo + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(clave.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private RuntimeException traducir(FalloRemoto fallo, Long ordenCompraId) {
        return switch (fallo.estado()) {
            case 404 -> new EntidadNoEncontradaException("Orden de compra", ordenCompraId);
            case 409 -> new RecepcionRechazadaException("Compras rechazó la recepción: " + fallo.detalle().orElse(
                    "la orden no admite recepciones, la cantidad supera el saldo o el proveedor no coincide"));
            case 400, 422 -> new OperacionInvalidaException("Compras no aceptó los datos de la recepción: "
                    + fallo.detalle().orElse("datos incompatibles"));
            default -> fallo;
        };
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record InspeccionResponse(boolean exito, Inspeccion datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Inspeccion(Set<Long> productos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record UsoResponse(boolean exito, Uso datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Uso(List<String> ordenes) {}

    record Recepcion(List<LineaRecepcionCompra> lineas, Long proveedorId, String referenciaExterna, Long bodegaId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OrdenResponse(boolean exito, Orden datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Orden(Long id, Long proveedorId, String estado, List<Linea> lineas, String numero) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Linea(Long productoId, BigDecimal saldo, BigDecimal precioUnitario, BigDecimal saldoBase,
                 BigDecimal precioBase, Long unidadBaseId) {
        LineaOrden enBase() {
            return new LineaOrden(productoId, saldoBase != null ? saldoBase : saldo,
                    precioBase != null ? precioBase : precioUnitario, unidadBaseId);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RecepcionResponse(boolean exito, IdRecepcion datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record IdRecepcion(Long id, List<LineaRegistrada> lineas) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LineaRegistrada(Long productoId, BigDecimal costoImporte) {}

    record Confirmacion(String referenciaExterna) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ConfirmacionResponse(boolean exito) {}

    record Despacho(String referencia, List<CostoProducto> lineas) {}

    record CostoProducto(Long productoId, BigDecimal costo) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DevolucionesResponse(boolean exito, List<Devolucion> datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DevolucionResponse(boolean exito, Devolucion datos) {}
}
