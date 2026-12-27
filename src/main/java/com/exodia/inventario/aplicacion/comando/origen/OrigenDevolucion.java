package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.request.RecepcionLineaRequest;
import com.exodia.inventario.repository.costeo.CostoRepository;
import com.exodia.inventario.repository.costeo.RespaldoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** La devolución de una venta (referenciaOrigenId) entra al costo con el que salió. */
@Component
@RequiredArgsConstructor
public class OrigenDevolucion implements OrigenRecepcion {

    private final CostoRepository costos;
    private final RespaldoRepository respaldos;

    @Override
    public TipoRecepcion tipo() {
        return TipoRecepcion.DEVOLUCION;
    }

    @Override
    public Preparacion preparar(Long empresaId, CrearRecepcionRequest request) {
        Long ventaId = request.referenciaOrigenId();
        if (ventaId == null) {
            return Preparacion.de(request.proveedorId());
        }
        Map<Long, List<RecepcionLineaRequest>> porProducto = request.lineas().stream()
                .collect(Collectors.groupingBy(RecepcionLineaRequest::productoId, TreeMap::new, Collectors.toList()));
        Map<Long, BigDecimal> precios = new LinkedHashMap<>();
        porProducto.forEach((producto, lineas) -> {
            Set<Long> unidades = lineas.stream().map(RecepcionLineaRequest::unidadId).collect(Collectors.toSet());
            if (unidades.size() > 1) {
                throw new OperacionInvalidaException("Registre la devolución del producto " + producto
                        + " en una sola unidad");
            }
            costos.bloquear(empresaId, producto);
            Long unidad = unidades.iterator().next();
            // Lo que salió está en unidad base; la línea puede venir en otra unidad del producto.
            BigDecimal factor = costos.factorABase(empresaId, producto, unidad)
                    .orElseThrow(() -> new OperacionInvalidaException("No hay conversión a la unidad base del producto "
                            + producto + " desde la unidad " + unidad));
            BigDecimal cantidad = lineas.stream().map(RecepcionLineaRequest::cantidad)
                    .reduce(BigDecimal.ZERO, BigDecimal::add).multiply(factor);
            var salida = costos.salidaDeVenta(empresaId, ventaId, producto);
            if (salida.cantidad().signum() <= 0) {
                throw new OperacionInvalidaException("La venta " + ventaId + " no sacó el producto " + producto);
            }
            if (cantidad.compareTo(salida.cantidad().subtract(salida.devuelta())) > 0) {
                throw new OperacionInvalidaException("La devolución del producto " + producto
                        + " supera lo que salió en la venta " + ventaId);
            }
            precios.put(producto, salida.importe().divide(salida.cantidad(), 6, RoundingMode.HALF_UP).multiply(factor));
        });
        Long cliente = respaldos.buscar(empresaId, ReferenciaRespaldo.VENTA, ventaId)
                .map(RespaldoRepository.Respaldo::terceroId).orElse(null);
        return new Preparacion(request.proveedorId(), cliente, precios, true);
    }
}
