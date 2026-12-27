package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.domain.vo.Equivalencia;
import com.exodia.inventario.domain.vo.SaldoCosto;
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
    private final EquivalenciaUnidad equivalencias;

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
            long base = costos.unidadBase(empresaId, producto).orElse(unidad);
            Equivalencia aBase = aBase(empresaId, producto, unidad, base);
            BigDecimal cantidad = aBase.convertir(lineas.stream().map(RecepcionLineaRequest::cantidad)
                    .reduce(BigDecimal.ZERO, BigDecimal::add), SaldoCosto.ESCALA);
            var salida = costos.salidaDeVenta(empresaId, ventaId, producto);
            BigDecimal sacado = sumar(empresaId, producto, salida.salida(), base);
            if (sacado.signum() <= 0) {
                throw new OperacionInvalidaException("La venta " + ventaId + " no sacó el producto " + producto);
            }
            if (cantidad.compareTo(sacado.subtract(sumar(empresaId, producto, salida.devuelta(), base))) > 0) {
                throw new OperacionInvalidaException("La devolución del producto " + producto
                        + " supera lo que salió en la venta " + ventaId);
            }
            precios.put(producto, aBase.convertir(salida.importe().divide(sacado, 6, RoundingMode.HALF_UP),
                    SaldoCosto.ESCALA));
        });
        Long cliente = respaldos.buscar(empresaId, ReferenciaRespaldo.VENTA, ventaId)
                .map(RespaldoRepository.Respaldo::terceroId).orElse(null);
        return new Preparacion(request.proveedorId(), cliente, precios, true);
    }

    private BigDecimal sumar(Long empresaId, Long producto, Map<Long, BigDecimal> porUnidad, long base) {
        return porUnidad.entrySet().stream()
                .map(e -> aBase(empresaId, producto, e.getKey(), base).convertir(e.getValue(), SaldoCosto.ESCALA))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Equivalencia aBase(Long empresaId, Long producto, long unidad, long base) {
        return equivalencias.resolver(empresaId, producto, unidad, base)
                .orElseThrow(() -> new OperacionInvalidaException("No hay conversión a la unidad base del producto "
                        + producto + " desde la unidad " + unidad));
    }
}
