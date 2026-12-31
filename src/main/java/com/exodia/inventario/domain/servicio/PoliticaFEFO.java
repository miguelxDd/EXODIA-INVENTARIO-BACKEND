package com.exodia.inventario.domain.servicio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;

public class PoliticaFEFO {

    public List<Long> ordenarContenedoresParaPicking(List<ContenedorConStock> disponibles) {
        if (disponibles == null || disponibles.isEmpty()) {
            return List.of();
        }

        return disponibles.stream()
                .sorted(Comparator
                        .comparing(ContenedorConStock::fechaVencimiento,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ContenedorConStock::creadoEn,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .map(ContenedorConStock::id)
                .toList();
    }

    public List<AsignacionContenedor> seleccionarContenedores(
            List<ContenedorConStock> disponibles,
            BigDecimal cantidadSolicitada) {

        if (disponibles == null || disponibles.isEmpty() || cantidadSolicitada == null
                || cantidadSolicitada.compareTo(BigDecimal.ZERO) <= 0) {
            return List.of();
        }

        List<ContenedorConStock> ordenados = disponibles.stream()
                .sorted(Comparator
                        .comparing(ContenedorConStock::fechaVencimiento,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ContenedorConStock::creadoEn,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        var resultado = new java.util.ArrayList<AsignacionContenedor>();
        BigDecimal pendiente = cantidadSolicitada;

        for (ContenedorConStock c : ordenados) {
            if (pendiente.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal disponible = c.cantidadDisponible();
            if (disponible.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal tomar = pendiente.min(disponible);
            resultado.add(new AsignacionContenedor(c.id(), tomar));
            pendiente = pendiente.subtract(tomar);
        }

        return List.copyOf(resultado);
    }

    public List<AsignacionContenedor> seleccionarContenedoresEnOrden(
            List<ContenedorConStock> disponibles,
            BigDecimal cantidadSolicitada) {

        if (disponibles == null || disponibles.isEmpty() || cantidadSolicitada == null
                || cantidadSolicitada.compareTo(BigDecimal.ZERO) <= 0) {
            return List.of();
        }

        var resultado = new java.util.ArrayList<AsignacionContenedor>();
        BigDecimal pendiente = cantidadSolicitada;

        for (ContenedorConStock c : disponibles) {
            if (pendiente.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal disponible = c.cantidadDisponible();
            if (disponible.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal tomar = pendiente.min(disponible);
            resultado.add(new AsignacionContenedor(c.id(), tomar));
            pendiente = pendiente.subtract(tomar);
        }

        return List.copyOf(resultado);
    }

    public record ContenedorConStock(
            Long id,
            LocalDate fechaVencimiento,
            OffsetDateTime creadoEn,
            BigDecimal cantidadDisponible
    ) {}

    public record AsignacionContenedor(
            Long contenedorId,
            BigDecimal cantidad
    ) {}
}
