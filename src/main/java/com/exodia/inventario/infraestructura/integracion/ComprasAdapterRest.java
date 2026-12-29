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

@Component
public class ComprasAdapterRest implements ComprasAdapter {
    private static final String RUTA = "/interno/v1/ordenes-compra/{id}";
    private final ClienteInterno compras;

    public ComprasAdapterRest(ClientesInternos clientes) {
        compras = clientes.para("compras");
    }

    @Override
    public OrdenCompra consultarOrden(Long empresaId, Long ordenCompraId) {
        try {
            var respuesta = compras.get(RUTA, ordenCompraId).credencial(Credencial.SERVICIO)
                    .acciones("compras.orden.consultar").empresa(empresaId).ejecutar(RespuestaOrden.class);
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
    public void registrarRecepcion(Long empresaId, Long ordenCompraId, String claveComando,
                                   Long proveedorId, Long bodegaId, List<LineaRecepcionCompra> lineas) {
        var cuerpo = new Recepcion(lineas, proveedorId, derivar("inv:", claveComando), bodegaId);
        try {
            var respuesta = compras.post(RUTA + "/recepciones", ordenCompraId).credencial(Credencial.SERVICIO)
                    .acciones("compras.recepcion.registrar").empresa(empresaId)
                    .idempotencia(derivar("inv-rec:", claveComando)).cuerpo(cuerpo).ejecutar(RespuestaRecepcion.class);
            if (!respuesta.exito() || respuesta.datos() == null || respuesta.datos().id() == null) {
                throw noDisponible();
            }
        } catch (FalloRemoto fallo) {
            throw traducir(fallo, ordenCompraId);
        }
    }

    private static FalloRemoto noDisponible() {
        return new FalloRemoto(503, null, null, Correlacion.obtener());
    }

    /** Mantiene la clave legible cuando cabe en el contrato de Compras y usa un hash cuando no. */
    static String derivar(String prefijo, String clave) {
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

    record Recepcion(List<LineaRecepcionCompra> lineas, Long proveedorId, String referenciaExterna, Long bodegaId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespuestaOrden(boolean exito, Orden datos) {}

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
    record RespuestaRecepcion(boolean exito, IdRecepcion datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record IdRecepcion(Long id) {}
}
