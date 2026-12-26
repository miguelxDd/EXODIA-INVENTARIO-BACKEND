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
import java.util.Map;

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
        Map<Long, BigDecimal> devueltas = new LinkedHashMap<>();
        request.lineas().stream().sorted(java.util.Comparator.comparing(RecepcionLineaRequest::productoId))
                .forEach(l -> devueltas.merge(l.productoId(), l.cantidad(), BigDecimal::add));
        Map<Long, BigDecimal> precios = new LinkedHashMap<>();
        devueltas.forEach((producto, cantidad) -> {
            costos.bloquear(empresaId, producto);
            var salida = costos.salidaDeVenta(empresaId, ventaId, producto);
            if (salida.cantidad().signum() <= 0) {
                throw new OperacionInvalidaException("La venta " + ventaId + " no sacó el producto " + producto);
            }
            if (cantidad.compareTo(salida.cantidad().subtract(salida.devuelta())) > 0) {
                throw new OperacionInvalidaException("La devolución del producto " + producto
                        + " supera lo que salió en la venta " + ventaId);
            }
            precios.put(producto, salida.importe().divide(salida.cantidad(), 6, RoundingMode.HALF_UP));
        });
        Long cliente = respaldos.buscar(empresaId, ReferenciaRespaldo.VENTA, ventaId)
                .map(RespaldoRepository.Respaldo::terceroId).orElse(null);
        return new Preparacion(request.proveedorId(), cliente, precios, true);
    }
}
