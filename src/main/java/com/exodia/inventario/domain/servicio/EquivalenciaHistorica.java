package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.vo.Equivalencia;

import java.util.Optional;

public class EquivalenciaHistorica {

    private final HistorialCambiosUnidad historial;
    private final EquivalenciaUnidad vigente;

    public EquivalenciaHistorica(HistorialCambiosUnidad historial, EquivalenciaUnidad vigente) {
        this.historial = historial;
        this.vigente = vigente;
    }

    public Optional<Equivalencia> aBase(long empresaId, long productoId, long unidadId, long baseId) {
        return porCambios(empresaId, productoId, unidadId, baseId)
                .or(() -> vigente.resolver(empresaId, productoId, unidadId, baseId));
    }

    public Optional<Equivalencia> porCambios(long empresaId, long productoId, long unidadId, long baseId) {
        if (unidadId == baseId) {
            return Optional.empty();
        }
        long actual = unidadId;
        Equivalencia acumulada = Equivalencia.IDENTIDAD;
        for (var paso : historial.aplicados(empresaId, productoId)) {
            if (paso.unidadAnteriorId() == actual) {
                acumulada = acumulada.por(paso.factor());
                actual = paso.unidadNuevaId();
            }
        }
        if (actual == unidadId) {
            return Optional.empty();
        }
        var hastaAqui = acumulada;
        return vigente.resolver(empresaId, productoId, actual, baseId).map(hastaAqui::por);
    }
}
