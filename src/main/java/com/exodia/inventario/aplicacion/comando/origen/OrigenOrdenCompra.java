package com.exodia.inventario.aplicacion.comando.origen;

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

    @Override
    public TipoRecepcion tipo() {
        return TipoRecepcion.ORDEN_COMPRA;
    }

    @Override
    public Preparacion preparar(Long empresaId, CrearRecepcionRequest request) {
        if (request.referenciaOrigenId() == null) {
            throw new OperacionInvalidaException("Recepcion tipo ORDEN_COMPRA requiere referenciaOrigenId");
        }
        var orden = compras.consultarOrden(empresaId, request.referenciaOrigenId());
        if (!orden.admiteRecepciones()) {
            throw new OperacionInvalidaException("La orden de compra " + orden.id() + " está en estado "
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
        for (RecepcionLineaRequest linea : request.lineas()) {
            if (!productos.contains(linea.productoId())) {
                throw new OperacionInvalidaException("El producto " + linea.productoId()
                        + " no pertenece a la orden de compra " + orden.id());
            }
            Long unidadBase = unidadesBase.get(linea.productoId());
            if (unidadBase != null && !unidadBase.equals(linea.unidadId())) {
                throw new OperacionInvalidaException("El producto " + linea.productoId()
                        + " de la orden de compra se recibe en su unidad base (id=" + unidadBase + ")");
            }
            if (linea.proveedorId() != null && !linea.proveedorId().equals(orden.proveedorId())) {
                throw new OperacionInvalidaException("El proveedor de la línea no coincide con el de la orden de compra");
            }
        }
        return new Preparacion(orden.proveedorId(), null, precios(orden), false);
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
    public void confirmar(Long empresaId, String claveComando, CrearRecepcionRequest request, Long proveedorId) {
        compras.registrarRecepcion(empresaId, request.referenciaOrigenId(), claveComando, proveedorId,
                sumarPorProducto(request.lineas()));
    }

    private List<ComprasAdapter.LineaRecepcionCompra> sumarPorProducto(List<RecepcionLineaRequest> lineas) {
        Map<Long, BigDecimal> totales = new LinkedHashMap<>();
        lineas.stream().filter(Objects::nonNull)
                .forEach(l -> totales.merge(l.productoId(), l.cantidad(), BigDecimal::add));
        return totales.entrySet().stream()
                .map(e -> new ComprasAdapter.LineaRecepcionCompra(e.getKey(), e.getValue())).toList();
    }
}
