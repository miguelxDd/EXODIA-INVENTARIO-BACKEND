package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.request.RecepcionLineaRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrigenOrdenCompra implements OrigenRecepcion {
    private final ComprasAdapter compras;
    private final Rotulos rotulos;
    private final BodegaRepository bodegas;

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
        if (orden.bodegaDestinoId() != null && bodegas.findById(orden.bodegaDestinoId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .map(b -> Boolean.TRUE.equals(b.getEsConsignacion())).orElse(false)) {
            throw new OperacionInvalidaException(documento(orden)
                    + " liquida mercadería en consignación que ya está en bodega: no se recibe");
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
        return new Preparacion(orden.proveedorId(), null, precios(orden), true,
                compras.productosEnInspeccion(empresaId, request.referenciaOrigenId()));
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
        var costos = compras.registrarRecepcion(empresaId, request.referenciaOrigenId(), claveComando, proveedorId,
                request.bodegaId(), sumarPorProducto(request.lineas()));
        avisarAlGuardar(empresaId, request.referenciaOrigenId(), claveComando);
        return costos;
    }

    // Si el aviso falla, Compras lo averigua sola al conciliar.
    private void avisarAlGuardar(Long empresaId, Long ordenId, String claveComando) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    compras.confirmarRecepcion(empresaId, ordenId, claveComando);
                } catch (RuntimeException fallo) {
                    log.warn("Compras no recibió la confirmación de la orden {}: {}", ordenId, fallo.toString());
                }
            }
        });
    }

    private List<ComprasAdapter.LineaRecepcionCompra> sumarPorProducto(List<RecepcionLineaRequest> lineas) {
        Map<Long, BigDecimal> totales = new LinkedHashMap<>();
        lineas.stream().filter(Objects::nonNull)
                .forEach(l -> totales.merge(l.productoId(), l.cantidad(), BigDecimal::add));
        return totales.entrySet().stream()
                .map(e -> new ComprasAdapter.LineaRecepcionCompra(e.getKey(), e.getValue())).toList();
    }
}
