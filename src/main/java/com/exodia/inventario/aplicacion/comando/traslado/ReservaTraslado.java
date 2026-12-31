package com.exodia.inventario.aplicacion.comando.traslado;

import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.comando.salida.FiltroVendible;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.enums.TipoTransferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Reserva;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.domain.modelo.transferencia.Transferencia;
import com.exodia.inventario.domain.modelo.transferencia.TransferenciaLinea;
import com.exodia.inventario.domain.servicio.PoliticaFEFO;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.contenedor.ReservaRepository;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.TreeSet;

@Component
@RequiredArgsConstructor
public class ReservaTraslado {

    private static final List<String> VIVAS = List.of("PENDIENTE", "PARCIAL");

    private final ReservaRepository reservas;
    private final ContenedorRepository contenedores;
    private final StockQueryService stock;
    private final ConfiguracionEmpresaService configuraciones;
    private final FiltroVendible filtroVendible;
    private final PoliticaFEFO reparto;
    private final Rotulos rotulos;

    public void reservarSiProcede(Transferencia transferencia, Boolean pedida) {
        ConfiguracionEmpresa configuracion =
                configuraciones.obtenerEntidadOCrear(transferencia.getEmpresa().getId());
        if (!(pedida != null ? pedida : Boolean.TRUE.equals(configuracion.getReservarTraslados()))) {
            return;
        }
        if (transferencia.getTipoTransferencia() == TipoTransferencia.POR_CONTENEDOR) {
            reservarContenedores(transferencia);
        } else {
            reservarProductos(transferencia, configuracion.getPoliticaSalida());
        }
    }

    public void consumir(Transferencia transferencia) {
        vivas(transferencia).forEach(reserva -> {
            reserva.setCantidadCumplida(reserva.getCantidadReservada());
            reserva.setEstado("CUMPLIDA");
            reservas.save(reserva);
        });
        reservas.flush();
    }

    public void liberar(Transferencia transferencia) {
        vivas(transferencia).forEach(reserva -> {
            reserva.setEstado("CANCELADA");
            reservas.save(reserva);
        });
    }

    private List<Reserva> vivas(Transferencia transferencia) {
        return reservas.findByEmpresaIdAndTipoReferenciaAndReferenciaIdAndEstadoIn(
                transferencia.getEmpresa().getId(), TipoReferencia.TRANSFERENCIA, transferencia.getId(), VIVAS);
    }

    private void reservarContenedores(Transferencia transferencia) {
        transferencia.getLineas().stream().map(TransferenciaLinea::getContenedorId).distinct().sorted()
                .forEach(id -> contenedores.findByIdForUpdate(transferencia.getEmpresa().getId(), id));
        for (TransferenciaLinea linea : transferencia.getLineas()) {
            Contenedor contenedor = contenedores.findById(linea.getContenedorId()).orElseThrow();
            BigDecimal disponible = stock.obtenerStockDisponible(contenedor.getId());
            if (linea.getCantidadSolicitada().compareTo(disponible) > 0) {
                throw new StockInsuficienteException(contenedor.getId(), linea.getCantidadSolicitada(), disponible);
            }
            reservar(transferencia, linea, contenedor, linea.getCantidadSolicitada());
        }
    }

    private void reservarProductos(Transferencia transferencia, String politica) {
        if ("MANUAL".equals(politica)) {
            throw new OperacionInvalidaException(
                    "Con política de salida MANUAL solo se reserva un traslado POR_CONTENEDOR");
        }
        var ids = new TreeSet<Long>();
        transferencia.getLineas().forEach(linea ->
                candidatos(transferencia, linea, politica).forEach(c -> ids.add(c.getContenedorId())));
        ids.forEach(id -> contenedores.findByIdForUpdate(transferencia.getEmpresa().getId(), id));

        for (TransferenciaLinea linea : transferencia.getLineas()) {
            var disponibles = filtroVendible
                    .filtrar(transferencia.getEmpresa().getId(), candidatos(transferencia, linea, politica)).stream()
                    .map(c -> new PoliticaFEFO.ContenedorConStock(c.getContenedorId(), c.getFechaVencimiento(),
                            null, c.getCantidadDisponible()))
                    .toList();
            var asignaciones = reparto.seleccionarContenedoresEnOrden(disponibles, linea.getCantidadSolicitada());
            BigDecimal total = asignaciones.stream().map(PoliticaFEFO.AsignacionContenedor::cantidad)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (total.compareTo(linea.getCantidadSolicitada()) < 0) {
                throw new OperacionInvalidaException("No hay stock disponible para reservar " + linea.getCantidadSolicitada()
                        .stripTrailingZeros().toPlainString() + " del " + rotulos.producto(transferencia.getEmpresa().getId(), linea.getProductoId())
                        + " en la bodega " + transferencia.getBodegaOrigen().getCodigo());
            }
            asignaciones.forEach(a -> reservar(transferencia, linea,
                    contenedores.findById(a.contenedorId()).orElseThrow(), a.cantidad()));
        }
    }

    private List<ContenedorStockProjection> candidatos(Transferencia transferencia, TransferenciaLinea linea,
                                                       String politica) {
        Long empresaId = transferencia.getEmpresa().getId();
        Long bodegaId = transferencia.getBodegaOrigen().getId();
        Long unidadId = linea.getUnidad().getId();
        return "FIFO".equals(politica)
                ? stock.obtenerContenedoresDisponiblesFIFO(empresaId, linea.getProductoId(), bodegaId, unidadId)
                : stock.obtenerContenedoresDisponiblesFEFO(empresaId, linea.getProductoId(), bodegaId, unidadId);
    }

    private void reservar(Transferencia transferencia, TransferenciaLinea linea, Contenedor contenedor,
                          BigDecimal cantidad) {
        reservas.saveAndFlush(Reserva.builder()
                .empresa(contenedor.getEmpresa())
                .contenedor(contenedor)
                .codigoBarras(contenedor.getCodigoBarras())
                .productoId(contenedor.getProductoId())
                .bodega(contenedor.getBodega())
                .cantidadReservada(cantidad)
                .estado("PENDIENTE")
                .tipoReferencia(TipoReferencia.TRANSFERENCIA)
                .referenciaId(transferencia.getId())
                .referenciaLineaId(linea.getId())
                .build());
    }
}
