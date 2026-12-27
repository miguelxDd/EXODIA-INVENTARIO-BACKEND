package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.SurtidoPickingService;
import com.exodia.inventario.aplicacion.comando.salida.ReservasDeReferencia;
import com.exodia.inventario.aplicacion.comando.salida.SurtidorPicking;
import com.exodia.inventario.aplicacion.comando.salida.ValidadorVentaPicking;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.evento.PickingCompletadoEvent;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.picking.OrdenPicking;
import com.exodia.inventario.domain.modelo.picking.PickingLinea;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.SurtirPickingRequest;
import com.exodia.inventario.interfaz.dto.response.OrdenPickingResponse;
import com.exodia.inventario.interfaz.dto.response.PickingReservaResponse;
import com.exodia.inventario.interfaz.mapper.PickingMapper;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.picking.OrdenPickingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class SurtidoPickingServiceImpl implements SurtidoPickingService {

    private static final Set<String> ABIERTA = Set.of("PENDIENTE", "PARCIAL");
    private static final String CERRADO = "CERRADO";

    private final OrdenPickingRepository ordenes;
    private final ContenedorRepository contenedores;
    private final ReservasDeReferencia reservas;
    private final SurtidorPicking surtidor;
    private final ValidadorVentaPicking validadorVenta;
    private final PickingMapper mapper;
    private final ApplicationEventPublisher eventos;

    @Override
    @Transactional
    public OrdenPickingResponse surtir(Long empresaId, Long ordenId, Long lineaId, SurtirPickingRequest request) {
        OrdenPicking orden = bloquear(empresaId, ordenId);
        exigirAbierta(orden, "surtir");
        PickingLinea linea = orden.getLineas().stream()
                .filter(l -> l.getId().equals(lineaId))
                .findFirst()
                .orElseThrow(() -> new EntidadNoEncontradaException("Linea de picking", lineaId));
        if (request.cantidad().compareTo(linea.getCantidadPendiente()) > 0) {
            throw new OperacionInvalidaException("La cantidad surtida (" + request.cantidad().toPlainString()
                    + ") supera lo pendiente de la linea ("
                    + linea.getCantidadPendiente().stripTrailingZeros().toPlainString() + ")");
        }
        if (orden.getTipoReferencia() == TipoReferencia.VENTA) {
            validadorVenta.exigir(orden);
        }

        Long contenedorId = request.contenedorId() != null ? request.contenedorId()
                : contenedores.findByEmpresaIdAndCodigoBarras(empresaId, request.codigoBarras().strip())
                .map(Contenedor::getId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", request.codigoBarras()));
        Contenedor contenedor = contenedores.findByIdForUpdate(contenedorId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", contenedorId));

        var libro = reservas.abrir(empresaId, orden.getTipoReferencia(), orden.getReferenciaId());
        surtidor.surtir(orden, linea, contenedor, request.cantidad(), libro);

        boolean completa = orden.getLineas().stream().allMatch(l -> l.getCantidadPendiente().signum() == 0);
        orden.setEstado(completa ? "COMPLETADO" : "PARCIAL");
        if (completa) {
            if (orden.getTipoReferencia() == TipoReferencia.VENTA) {
                libro.cerrar();
            }
            publicarSalida(orden);
        }
        return mapper.toResponse(ordenes.saveAndFlush(orden));
    }

    @Override
    @Transactional
    public OrdenPickingResponse cerrar(Long empresaId, Long ordenId, String motivo) {
        OrdenPicking orden = bloquear(empresaId, ordenId);
        if (CERRADO.equals(orden.getEstado())) {
            return mapper.toResponse(orden);
        }
        exigirAbierta(orden, "cerrar");
        reservas.abrir(empresaId, orden.getTipoReferencia(), orden.getReferenciaId()).cerrar();
        reservas.abrir(empresaId, TipoReferencia.PICKING, orden.getId()).cerrar();
        orden.setEstado(CERRADO);
        orden.setMotivoCierre(motivo);
        orden.setCerradoEn(OffsetDateTime.now());
        publicarSalida(orden);
        return mapper.toResponse(ordenes.saveAndFlush(orden));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PickingReservaResponse> reservas(Long empresaId, Long ordenId) {
        OrdenPicking orden = ordenes.findById(ordenId)
                .filter(o -> o.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("OrdenPicking", ordenId));
        return Stream.concat(
                        reservas.abrir(empresaId, orden.getTipoReferencia(), orden.getReferenciaId()).pendientes().stream(),
                        reservas.abrir(empresaId, TipoReferencia.PICKING, orden.getId()).pendientes().stream())
                .distinct()
                .map(r -> new PickingReservaResponse(r.getId(), r.getProductoId(), r.getContenedor().getId(),
                        r.getContenedor().getCodigoBarras(), r.getContenedor().getUbicacion().getId(),
                        r.getContenedor().getUbicacion().getCodigo(), r.getCantidadPendiente()))
                .toList();
    }

    private OrdenPicking bloquear(Long empresaId, Long ordenId) {
        return ordenes.findByIdForUpdate(ordenId)
                .filter(o -> o.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("OrdenPicking", ordenId));
    }

    private void exigirAbierta(OrdenPicking orden, String accion) {
        if (!ABIERTA.contains(orden.getEstado())) {
            throw new OperacionInvalidaException(
                    "No se puede " + accion + " una orden en estado " + orden.getEstado());
        }
    }

    private void publicarSalida(OrdenPicking orden) {
        var surtidas = orden.getLineas().stream()
                .filter(l -> l.getCantidadPickeada() != null && l.getCantidadPickeada().compareTo(BigDecimal.ZERO) > 0)
                .toList();
        if (!surtidas.isEmpty()) {
            eventos.publishEvent(new PickingCompletadoEvent(orden.getId(), orden.getEmpresa().getId(),
                    orden.getBodega().getId(), surtidas.stream().map(PickingLinea::getProductoId).distinct().toList(),
                    surtidas.size()));
        }
    }
}
