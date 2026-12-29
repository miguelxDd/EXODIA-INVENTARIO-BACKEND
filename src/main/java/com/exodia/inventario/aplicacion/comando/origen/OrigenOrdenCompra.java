package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.request.RecepcionLineaRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class OrigenOrdenCompra implements OrigenRecepcion {
    private final ComprasAdapter compras;
    private final Rotulos rotulos;

    @Override
    public TipoRecepcion tipo() {
        return TipoRecepcion.ORDEN_COMPRA;
    }

    @Override
    public Preparacion preparar(Long empresaId, CrearRecepcionRequest request) {
        if (request.referenciaOrigenId() == null) {
            throw new OperacionInvalidaException("Recepción tipo ORDEN_COMPRA requiere referenciaOrigenId");
        }
        var orden = compras.consultarOrden(empresaId, request.referenciaOrigenId());
        if (!orden.admiteRecepciones()) {
            throw new OperacionInvalidaException(documento(orden) + " está en estado "
                    + orden.estado() + " y no admite recepciones");
        }
        if (request.proveedorId() != null && !request.proveedorId().equals(orden.proveedorId())) {
            throw new OperacionInvalidaException("El proveedor no coincide con el de la orden de compra");
        }
        Set<Long> productos = orden.lineas().stream().map(ComprasAdapter.LineaOrden::productoId)
                .collect(Collectors.toSet());
        Map<Long, Long> unidadesBase = orden.lineas().stream().filter(l -> l.unidadBaseId() != null)
                .collect(Collectors.toMap(ComprasAdapter.LineaOrden::productoId,
                        ComprasAdapter.LineaOrden::unidadBaseId, (a, b) -> a));
        int numeroLinea = 0;
        for (RecepcionLineaRequest linea : request.lineas()) {
            numeroLinea++;
            if (!productos.contains(linea.productoId())) {
                throw new OperacionInvalidaException(producto(empresaId, linea, numeroLinea) + " no pertenece a "
                        + (orden.numero() == null ? "la orden de compra" : "la orden de compra " + orden.numero()));
            }
            Long unidadBase = unidadesBase.get(linea.productoId());
            if (unidadBase != null && !unidadBase.equals(linea.unidadId())) {
                throw new OperacionInvalidaException(producto(empresaId, linea, numeroLinea)
                        + " se recibe en su unidad base: " + rotulos.unidad(empresaId, unidadBase));
            }
            if (linea.proveedorId() != null && !linea.proveedorId().equals(orden.proveedorId())) {
                throw new OperacionInvalidaException("El proveedor de la línea no coincide con el de la orden de compra");
            }
        }
        return new Preparacion(orden.proveedorId(), null, precios(orden), true);
    }

    private static String documento(ComprasAdapter.OrdenCompra orden) {
        return orden.numero() == null ? "La orden de compra" : "La orden de compra " + orden.numero();
    }

    private String producto(Long empresaId, RecepcionLineaRequest linea, int numeroLinea) {
        return rotulos.ficha(empresaId, linea.productoId()).map(f -> "El producto " + f)
                .orElse("El producto de la línea " + numeroLinea);
    }

    private Map<Long, BigDecimal> precios(ComprasAdapter.OrdenCompra orden) {
        Map<Long, BigDecimal> cantidades = new LinkedHashMap<>();
        Map<Long, BigDecimal> importes = new LinkedHashMap<>();
        orden.lineas().stream().filter(l -> l.precioBase() != null && l.saldoBase() != null && l.saldoBase().signum() > 0)
                .forEach(l -> {
                    cantidades.merge(l.productoId(), l.saldoBase(), BigDecimal::add);
                    importes.merge(l.productoId(), l.saldoBase().multiply(l.precioBase()), BigDecimal::add);
                });
        cantidades.replaceAll((p, q) -> importes.get(p).divide(q, 6, RoundingMode.HALF_UP));
        return cantidades;
    }

    @Override
    public Map<Long, BigDecimal> confirmar(Long empresaId, String claveComando, CrearRecepcionRequest request,
                                           Long proveedorId) {
        return compras.registrarRecepcion(empresaId, request.referenciaOrigenId(), claveComando, proveedorId,
                request.bodegaId(), sumarPorProducto(request.lineas()));
    }

    private List<ComprasAdapter.LineaRecepcionCompra> sumarPorProducto(List<RecepcionLineaRequest> lineas) {
        Map<Long, BigDecimal> totales = new LinkedHashMap<>();
        lineas.stream().filter(Objects::nonNull)
                .forEach(l -> totales.merge(l.productoId(), l.cantidad(), BigDecimal::add));
        return totales.entrySet().stream()
                .map(e -> new ComprasAdapter.LineaRecepcionCompra(e.getKey(), e.getValue())).toList();
    }
}
