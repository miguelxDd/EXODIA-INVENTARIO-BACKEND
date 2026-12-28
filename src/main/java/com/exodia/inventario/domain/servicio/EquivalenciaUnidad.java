package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.vo.Equivalencia;

import java.util.Optional;

/** Única fuente de factores entre unidades: identidad, magnitud común y, para las propias, las reglas de la empresa. */
public class EquivalenciaUnidad {

    private final MedidasUnidad medidas;
    private final ReglasConversion reglas;

    public EquivalenciaUnidad(MedidasUnidad medidas, ReglasConversion reglas) {
        this.medidas = medidas;
        this.reglas = reglas;
    }

    public Optional<Equivalencia> resolver(long empresaId, Long productoId, long origenId, long destinoId) {
        if (origenId == destinoId) {
            return Optional.of(Equivalencia.IDENTIDAD);
        }
        return universal(empresaId, origenId, destinoId)
                .or(() -> reglas.buscar(empresaId, productoId, origenId, destinoId).map(regla ->
                        regla.unidadOrigenId() == origenId ? regla.equivalencia() : regla.equivalencia().inversa()));
    }

    private Optional<Equivalencia> universal(long empresaId, long origenId, long destinoId) {
        return medidas.medida(empresaId, origenId).flatMap(origen -> medidas.medida(empresaId, destinoId)
                .filter(origen::comparableCon)
                .map(destino -> new Equivalencia(origen.factorReferencia(), destino.factorReferencia())));
    }
}
