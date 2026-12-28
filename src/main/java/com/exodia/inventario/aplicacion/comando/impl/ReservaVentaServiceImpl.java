package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.aplicacion.comando.salida.CoherenciaContenedor;
import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.comando.ReservaVentaService;
import com.exodia.inventario.aplicacion.comando.salida.SelectorStockVenta;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Reserva;
import com.exodia.inventario.domain.politica.PoliticaUbicacionReservable;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.ReservaVentaException;
import com.exodia.inventario.interfaz.dto.request.AjusteVentaLineaRequest;
import com.exodia.inventario.interfaz.dto.request.ReservarVentaRequest;
import com.exodia.inventario.interfaz.dto.response.ReservasVentaResponse;
import com.exodia.inventario.interfaz.mapper.ReservaMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.contenedor.ReservaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ReservaVentaServiceImpl implements ReservaVentaService {

    private static final List<String> VIGENTES = List.of("PENDIENTE", "PARCIAL");

    private final ReservaRepository reservas;
    private final BodegaRepository bodegas;
    private final SelectorStockVenta selector;
    private final ConfiguracionEmpresaService configuracion;
    private final PoliticaUbicacionReservable reservables;
    private final ReservaMapper mapper;
    private final JdbcTemplate jdbc;
    private final PoliticaDeduccionStock deduccion;
    private final Rotulos rotulos;

    @Override
    public ReservasVentaResponse reservar(Long empresaId, ReservarVentaRequest request) {
        bloquear(empresaId, request.ventaId());
        if (Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM inv_salidas_venta WHERE empresa_id = ? AND venta_id = ?)",
                Boolean.class, empresaId, request.ventaId()))) {
            throw ReservaVentaException.ventaDespachada();
        }
        bodegas.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId) && Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));
        var ajustes = configuracion.obtenerEntidadOCrear(empresaId);
        OffsetDateTime hasta = request.vigenteHasta() != null ? request.vigenteHasta()
                : OffsetDateTime.now().plusHours(ajustes.getExpiracionReservaHoras());
        if (!hasta.isAfter(OffsetDateTime.now())) {
            throw new OperacionInvalidaException("La vigencia de la reserva debe ser futura");
        }

        var pendientes = pendientesDeReservar(empresaId, request);
        if (!pendientes.isEmpty()) {
            String politica = "FIFO".equals(ajustes.getPoliticaSalida()) ? "FIFO" : "FEFO";
            var seleccion = selector.preparar(empresaId, request.bodegaId(), null, politica, pendientes);
            for (var linea : seleccion.lineasEnOrdenDeAsignacion()) {
                String lotes = selector.lotesPedidos(empresaId, linea);
                for (var parte : seleccion.asignar(linea, c -> reservables.impedimento(c.getUbicacion()))) {
                    Contenedor contenedor = seleccion.contenedor(parte.contenedorId());
                    if (linea.contenedorId() != null) {
                        exigirApartable(empresaId, request.bodegaId(), linea, contenedor, seleccion);
                    }
                    apartar(contenedor, parte.cantidad(), request.ventaId(), linea, lotes, hasta);
                }
            }
        }
        return consultar(empresaId, request.ventaId());
    }

    @Override
    public ReservasVentaResponse liberar(Long empresaId, Long ventaId) {
        bloquear(empresaId, ventaId);
        reservas.findByEmpresaIdAndTipoReferenciaAndReferenciaIdAndEstadoIn(
                        empresaId, TipoReferencia.VENTA, ventaId, VIGENTES)
                .forEach(r -> r.setEstado("CANCELADA"));
        reservas.flush();
        return consultar(empresaId, ventaId);
    }

    @Override
    @Transactional(readOnly = true)
    public ReservasVentaResponse consultar(Long empresaId, Long ventaId) {
        return new ReservasVentaResponse(ventaId, mapper.toResponseList(deLaVenta(empresaId, ventaId)));
    }

    private List<Reserva> deLaVenta(Long empresaId, Long ventaId) {
        return reservas.findByEmpresaIdAndTipoReferenciaAndReferenciaIdAndEstadoIn(empresaId, TipoReferencia.VENTA,
                ventaId, List.of("PENDIENTE", "PARCIAL", "CUMPLIDA"));
    }

    private List<AjusteVentaLineaRequest> pendientesDeReservar(Long empresaId, ReservarVentaRequest request) {
        if (request.lineas().stream().map(ReservarVentaRequest.Linea::referenciaLineaId).distinct().count()
                != request.lineas().size()) {
            throw new OperacionInvalidaException("Cada línea de la venta se envía una sola vez");
        }
        var existentes = deLaVenta(empresaId, request.ventaId()).stream()
                .filter(r -> r.getReferenciaLineaId() != null)
                .collect(Collectors.groupingBy(Reserva::getReferenciaLineaId));
        var pendientes = new ArrayList<AjusteVentaLineaRequest>();
        for (var linea : request.lineas()) {
            var previas = existentes.get(linea.referenciaLineaId());
            if (previas == null) {
                pendientes.add(comoSalida(linea));
            } else if (previas.stream().anyMatch(r -> !r.getProductoId().equals(linea.productoId())
                            || !Objects.equals(r.getContenedorSolicitadoId(), linea.contenedorId())
                            || !Objects.equals(r.getLotesSolicitados(),
                                    selector.lotesPedidos(empresaId, comoSalida(linea))))
                    || previas.stream().map(Reserva::getCantidadReservada).reduce(BigDecimal.ZERO, BigDecimal::add)
                            .compareTo(linea.cantidad()) != 0) {
                throw ReservaVentaException.lineaDistinta();
            }
        }
        return pendientes;
    }

    private static AjusteVentaLineaRequest comoSalida(ReservarVentaRequest.Linea linea) {
        return new AjusteVentaLineaRequest(linea.productoId(), linea.unidadId(), linea.cantidad(),
                linea.contenedorId(), linea.referenciaLineaId(), linea.loteId(), linea.numeroLote());
    }

    /** Lo elegido a mano no pasa por la selección, así que se comprueba lo que ella garantiza. */
    private void exigirApartable(Long empresaId, Long bodegaId, AjusteVentaLineaRequest linea,
                                 Contenedor contenedor, SelectorStockVenta.Seleccion seleccion) {
        CoherenciaContenedor.exigir(contenedor, empresaId, bodegaId, linea.productoId(), linea.unidadId(),
                rotulos.unidad(empresaId, linea.unidadId()), rotulos);
        BigDecimal disponible = seleccion.disponible(contenedor.getId());
        if (!deduccion.evaluar(contenedor.getEstado().getCodigo(), disponible, linea.cantidad()).valido()) {
            throw new StockInsuficienteException(contenedor.getId(), linea.cantidad(), disponible);
        }
    }

    private void apartar(Contenedor contenedor, BigDecimal cantidad, Long ventaId, AjusteVentaLineaRequest linea,
                         String lotes, OffsetDateTime hasta) {
        reservas.saveAndFlush(Reserva.builder()
                .empresa(contenedor.getEmpresa())
                .contenedor(contenedor)
                .codigoBarras(contenedor.getCodigoBarras())
                .productoId(contenedor.getProductoId())
                .bodega(contenedor.getBodega())
                .cantidadReservada(cantidad)
                .estado("PENDIENTE")
                .tipoReferencia(TipoReferencia.VENTA)
                .referenciaId(ventaId)
                .referenciaLineaId(linea.referenciaLineaId())
                .contenedorSolicitadoId(linea.contenedorId())
                .lotesSolicitados(lotes)
                .fechaExpiracion(hasta)
                .build());
    }

    private void bloquear(Long empresaId, Long ventaId) {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 2))", rs -> null,
                "inv-reserva-venta:" + empresaId + ":" + ventaId);
    }
}
