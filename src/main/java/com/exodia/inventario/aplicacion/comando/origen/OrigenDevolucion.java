package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.domain.servicio.EquivalenciaHistorica;
import com.exodia.inventario.domain.vo.Equivalencia;
import com.exodia.inventario.domain.vo.SaldoCosto;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.request.RecepcionLineaRequest;
import com.exodia.inventario.repository.costeo.CostoRepository;
import com.exodia.inventario.repository.costeo.RespaldoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapterRest;
import com.exodia.inventario.infraestructura.integracion.VentasAdapter;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
@Slf4j
@Component
@RequiredArgsConstructor
public class OrigenDevolucion implements OrigenRecepcion {
    private final VentasAdapter ventas;

    private final CostoRepository costos;
    private final RespaldoRepository respaldos;
    private final EquivalenciaHistorica equivalencias;
    private final UnidadRepository unidades;
    private final Rotulos rotulos;

    @Override
    public TipoRecepcion tipo() {
        return TipoRecepcion.DEVOLUCION;
    }

    /** Lo devuelto en la unidad que era base al vender entra en la base vigente. */
    @Override
    public CrearRecepcionRequest normalizar(Long empresaId, CrearRecepcionRequest request) {
        if (request.referenciaOrigenId() == null) {
            return request;
        }
        var lineas = request.lineas().stream().map(l -> enBaseVigente(empresaId, l)).toList();
        return new CrearRecepcionRequest(request.bodegaId(), request.tipoRecepcion(), request.referenciaOrigenId(),
                request.proveedorId(), request.comentarios(), lineas, request.documento());
    }

    @Override
    public Map<Long, BigDecimal> confirmar(Long empresaId, String claveComando, CrearRecepcionRequest request,
                                           Long proveedorId) {
        Long ventaId = request.referenciaOrigenId();
        if (ventaId == null) {
            return Map.of();
        }
        String referencia = ComprasAdapterRest.derivar("inv:", claveComando);
        var recibido = request.lineas().stream()
                .map(l -> new VentasAdapter.LineaVentaSolicitud(l.productoId(), l.unidadId(), l.cantidad())).toList();
        ventas.recibirDevolucion(empresaId, ventaId, referencia, recibido)
                .ifPresent(numero -> avisarAlGuardar(empresaId, ventaId, referencia));
        return Map.of();
    }

    private void avisarAlGuardar(Long empresaId, Long ventaId, String referencia) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    ventas.confirmarDevolucion(empresaId, ventaId, referencia);
                } catch (RuntimeException fallo) {
                    log.warn("Ventas no recibió la confirmación de la devolución de la venta {}: {}", ventaId,
                            fallo.toString());
                }
            }
        });
    }

    private RecepcionLineaRequest enBaseVigente(Long empresaId, RecepcionLineaRequest l) {
        var base = costos.unidadBase(empresaId, l.productoId()).orElse(null);
        var cambio = base == null ? null
                : equivalencias.porCambios(empresaId, l.productoId(), l.unidadId(), base).orElse(null);
        if (cambio == null) {
            return l;
        }
        int decimales = unidades.findById(base).map(u -> Math.min(u.getDecimales(), 6)).orElse(6);
        return new RecepcionLineaRequest(l.productoId(), base, l.ubicacionId(),
                cambio.convertir(l.cantidad(), decimales),
                l.cantidadMerma() == null ? null : cambio.convertir(l.cantidadMerma(), decimales),
                l.precioUnitario() == null ? null : cambio.convertirUnitario(l.precioUnitario(), 6),
                l.numeroLote(), l.fechaVencimiento(), l.proveedorId(), l.codigoBarras(), l.codigoNuevo(),
                l.numeroSerie(), l.marcaId(), l.origenId(), l.infoGarantia(), l.aplicarMermaSugerida(),
                l.paisOrigenCodigo());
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
                throw new OperacionInvalidaException("Registre la devolución de " + nombre(empresaId, producto)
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
                throw new OperacionInvalidaException("La venta de origen no sacó " + nombre(empresaId, producto));
            }
            if (cantidad.compareTo(sacado.subtract(sumar(empresaId, producto, salida.devuelta(), base))) > 0) {
                throw new OperacionInvalidaException("La devolución de " + nombre(empresaId, producto)
                        + " supera lo que salió en la venta de origen");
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

    private String nombre(Long empresaId, Long producto) {
        return rotulos.ficha(empresaId, producto).map(f -> "el producto " + f).orElse("uno de los productos");
    }

    private Equivalencia aBase(Long empresaId, Long producto, long unidad, long base) {
        return equivalencias.aBase(empresaId, producto, unidad, base)
                .orElseThrow(() -> new OperacionInvalidaException("No hay conversión de "
                        + rotulos.unidad(empresaId, unidad) + " a la unidad base de " + nombre(empresaId, producto)));
    }
}
