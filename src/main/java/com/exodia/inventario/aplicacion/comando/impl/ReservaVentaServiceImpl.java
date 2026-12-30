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
import com.exodia.inventario.interfaz.dto.request.ReservarPedidoRequest;
import com.exodia.inventario.interfaz.dto.request.ReservarVentaRequest;
import com.exodia.inventario.interfaz.dto.request.TraspasarReservaRequest;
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
        bloquear(empresaId, TipoReferencia.VENTA, request.ventaId());
        exigirSinDespachar(empresaId, request.ventaId());
        return apartar(empresaId, TipoReferencia.VENTA, request);
    }

    @Override
    public ReservasVentaResponse reservarPedido(Long empresaId, ReservarPedidoRequest request) {
        bloquear(empresaId, TipoReferencia.PEDIDO_VENTA, request.pedidoId());
        return apartar(empresaId, TipoReferencia.PEDIDO_VENTA, new ReservarVentaRequest(request.pedidoId(),
                request.bodegaId(), request.vigenteHasta(), request.lineas()));
    }

    @Override
    public ReservasVentaResponse traspasar(Long empresaId, Long pedidoId, TraspasarReservaRequest request) {
        bloquear(empresaId, TipoReferencia.PEDIDO_VENTA, pedidoId);
        bloquear(empresaId, TipoReferencia.VENTA, request.ventaId());
        exigirSinDespachar(empresaId, request.ventaId());
        var destino = request.lineas().stream().collect(Collectors.toMap(
                TraspasarReservaRequest.Linea::referenciaPedido, TraspasarReservaRequest.Linea::referenciaVenta));
        for (var reserva : reservas.findByEmpresaIdAndTipoReferenciaAndReferenciaIdAndEstadoIn(
                empresaId, TipoReferencia.PEDIDO_VENTA, pedidoId, VIGENTES)) {
            Long linea = destino.get(reserva.getReferenciaLineaId());
            if (linea == null) continue;
            reserva.setTipoReferencia(TipoReferencia.VENTA);
            reserva.setReferenciaId(request.ventaId());
            reserva.setReferenciaLineaId(linea);
        }
        reservas.flush();
        return consultar(empresaId, request.ventaId());
    }

    private void exigirSinDespachar(Long empresaId, Long ventaId) {
        if (Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM inv_salidas_venta WHERE empresa_id = ? AND venta_id = ?)",
                Boolean.class, empresaId, ventaId))) {
            throw ReservaVentaException.ventaDespachada();
        }
    }

    private ReservasVentaResponse apartar(Long empresaId, TipoReferencia tipo, ReservarVentaRequest request) {
        bodegas.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId) && Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));
        var ajustes = configuracion.obtenerEntidadOCrear(empresaId);
        OffsetDateTime hasta = request.vigenteHasta() != null ? request.vigenteHasta()
                : OffsetDateTime.now().plusHours(ajustes.getExpiracionReservaHoras());
        if (!hasta.isAfter(OffsetDateTime.now())) {
            throw new OperacionInvalidaException("La vigencia de la reserva debe ser futura");
        }

        var pendientes = pendientesDeReservar(empresaId, tipo, request);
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
                    guardar(tipo, contenedor, parte.cantidad(), request.ventaId(), linea, lotes, hasta);
                }
            }
        }
        return respuesta(empresaId, tipo, request.ventaId());
    }

    @Override
    public ReservasVentaResponse liberar(Long empresaId, Long ventaId) {
        return soltar(empresaId, TipoReferencia.VENTA, ventaId);
    }

    @Override
    public ReservasVentaResponse liberarPedido(Long empresaId, Long pedidoId) {
        return soltar(empresaId, TipoReferencia.PEDIDO_VENTA, pedidoId);
    }

    @Override
    @Transactional(readOnly = true)
    public ReservasVentaResponse consultar(Long empresaId, Long ventaId) {
        return respuesta(empresaId, TipoReferencia.VENTA, ventaId);
    }

    @Override
    @Transactional(readOnly = true)
    public ReservasVentaResponse consultarPedido(Long empresaId, Long pedidoId) {
        return respuesta(empresaId, TipoReferencia.PEDIDO_VENTA, pedidoId);
    }

    private ReservasVentaResponse soltar(Long empresaId, TipoReferencia tipo, Long referenciaId) {
        bloquear(empresaId, tipo, referenciaId);
        reservas.findByEmpresaIdAndTipoReferenciaAndReferenciaIdAndEstadoIn(empresaId, tipo, referenciaId, VIGENTES)
                .forEach(r -> r.setEstado("CANCELADA"));
        reservas.flush();
        return respuesta(empresaId, tipo, referenciaId);
    }

    private ReservasVentaResponse respuesta(Long empresaId, TipoReferencia tipo, Long referenciaId) {
        return new ReservasVentaResponse(referenciaId, mapper.toResponseList(deDocumento(empresaId, tipo, referenciaId)));
    }

    private List<Reserva> deDocumento(Long empresaId, TipoReferencia tipo, Long referenciaId) {
        return reservas.findByEmpresaIdAndTipoReferenciaAndReferenciaIdAndEstadoIn(empresaId, tipo,
                referenciaId, List.of("PENDIENTE", "PARCIAL", "CUMPLIDA"));
    }

    private List<AjusteVentaLineaRequest> pendientesDeReservar(Long empresaId, TipoReferencia tipo,
                                                                 ReservarVentaRequest request) {
        if (request.lineas().stream().map(ReservarVentaRequest.Linea::referenciaLineaId).distinct().count()
                != request.lineas().size()) {
            throw new OperacionInvalidaException("Cada línea de la venta se envía una sola vez");
        }
        var existentes = deDocumento(empresaId, tipo, request.ventaId()).stream()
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

    private void guardar(TipoReferencia tipo, Contenedor contenedor, BigDecimal cantidad, Long ventaId, AjusteVentaLineaRequest linea,
                         String lotes, OffsetDateTime hasta) {
        reservas.saveAndFlush(Reserva.builder()
                .empresa(contenedor.getEmpresa())
                .contenedor(contenedor)
                .codigoBarras(contenedor.getCodigoBarras())
                .productoId(contenedor.getProductoId())
                .bodega(contenedor.getBodega())
                .cantidadReservada(cantidad)
                .estado("PENDIENTE")
                .tipoReferencia(tipo)
                .referenciaId(ventaId)
                .referenciaLineaId(linea.referenciaLineaId())
                .contenedorSolicitadoId(linea.contenedorId())
                .lotesSolicitados(lotes)
                .fechaExpiracion(hasta)
                .build());
    }

    private void bloquear(Long empresaId, TipoReferencia tipo, Long referenciaId) {
        String clave = tipo == TipoReferencia.VENTA ? "inv-reserva-venta:" : "inv-reserva-pedido:";
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 2))", rs -> null,
                clave + empresaId + ":" + referenciaId);
    }
}
