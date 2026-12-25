package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.request.RecepcionLineaRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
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
    public Long preparar(Long empresaId, CrearRecepcionRequest request) {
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
        for (RecepcionLineaRequest linea : request.lineas()) {
            if (!productos.contains(linea.productoId())) {
                throw new OperacionInvalidaException("El producto " + linea.productoId()
                        + " no pertenece a la orden de compra " + orden.id());
            }
            if (linea.proveedorId() != null && !linea.proveedorId().equals(orden.proveedorId())) {
                throw new OperacionInvalidaException("El proveedor de la línea no coincide con el de la orden de compra");
            }
        }
        return orden.proveedorId();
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
