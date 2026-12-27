package com.exodia.inventario.aplicacion.comando.salida;

import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Reserva;
import com.exodia.inventario.domain.servicio.PoliticaFEFO;
import com.exodia.inventario.repository.contenedor.ReservaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Las reservas de un documento cuentan como disponibles solo para él y son lo primero que consume su salida. */
@Component
@RequiredArgsConstructor
public class ReservasDeReferencia {

    private static final String PENDIENTE = "PENDIENTE";
    private static final String PARCIAL = "PARCIAL";

    private final ReservaRepository reservaRepository;

    public Libro abrir(Long empresaId, TipoReferencia tipo, Long referenciaId) {
        List<Reserva> propias = tipo == null || referenciaId == null ? List.of()
                : reservaRepository.findByEmpresaIdAndTipoReferenciaAndReferenciaIdAndEstadoIn(
                        empresaId, tipo, referenciaId, List.of(PENDIENTE, PARCIAL));
        return new Libro(propias);
    }

    public class Libro {

        private final List<Reserva> propias;

        private Libro(List<Reserva> propias) {
            this.propias = propias;
        }

        public boolean vacio() {
            return propias.stream().allMatch(r -> r.getCantidadPendiente().signum() <= 0);
        }

        public List<Reserva> pendientes() {
            return propias.stream().filter(r -> r.getCantidadPendiente().signum() > 0).toList();
        }

        public BigDecimal pendienteEn(Long contenedorId) {
            return propias.stream()
                    .filter(r -> r.getContenedor().getId().equals(contenedorId))
                    .map(Reserva::getCantidadPendiente)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        public List<Long> contenedores(Long productoId, Long bodegaId) {
            return propias.stream()
                    .filter(r -> r.getProductoId().equals(productoId) && r.getBodega().getId().equals(bodegaId))
                    .map(r -> r.getContenedor().getId())
                    .distinct()
                    .toList();
        }

        public List<PoliticaFEFO.AsignacionContenedor> asignar(List<PoliticaFEFO.ContenedorConStock> enOrden,
                                                               BigDecimal cantidad, PoliticaFEFO reparto) {
            var tomado = new LinkedHashMap<Long, BigDecimal>();
            BigDecimal restante = cantidad;
            for (var c : enOrden) {
                BigDecimal parte = restante.min(pendienteEn(c.id())).min(c.cantidadDisponible());
                if (parte.signum() > 0) {
                    tomado.put(c.id(), parte);
                    restante = restante.subtract(parte);
                }
            }
            if (restante.signum() > 0) {
                var libres = new ArrayList<PoliticaFEFO.ContenedorConStock>();
                for (var c : enOrden) {
                    libres.add(new PoliticaFEFO.ContenedorConStock(c.id(), c.fechaVencimiento(),
                            c.creadoEn(), c.cantidadDisponible()
                            .subtract(tomado.getOrDefault(c.id(), BigDecimal.ZERO))));
                }
                libres.removeIf(c -> c.cantidadDisponible().signum() <= 0);
                reparto.seleccionarContenedoresEnOrden(libres, restante)
                        .forEach(a -> tomado.merge(a.contenedorId(), a.cantidad(), BigDecimal::add));
            }
            return tomado.entrySet().stream()
                    .map(e -> new PoliticaFEFO.AsignacionContenedor(e.getKey(), e.getValue()))
                    .toList();
        }

        public void consumir(Long contenedorId, BigDecimal cantidad) {
            BigDecimal pendiente = cantidad;
            for (Reserva r : propias) {
                if (pendiente.signum() <= 0) return;
                if (!r.getContenedor().getId().equals(contenedorId) || r.getCantidadPendiente().signum() <= 0) continue;
                BigDecimal parte = pendiente.min(r.getCantidadPendiente());
                r.setCantidadCumplida(r.getCantidadCumplida().add(parte));
                pendiente = pendiente.subtract(parte);
                r.setEstado(r.getCantidadPendiente().signum() == 0 ? "CUMPLIDA" : PARCIAL);
                reservaRepository.save(r);
            }
        }

        /** Una venta despachada no puede dejar nada reservado. */
        public void cerrar() {
            propias.stream().filter(r -> r.getCantidadPendiente().signum() > 0).forEach(r -> {
                r.setEstado("CANCELADA");
                reservaRepository.save(r);
            });
        }
    }
}
