package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.vo.Equivalencia;
import com.exodia.inventario.domain.vo.ReglaConversion;

import java.util.Optional;

/** Única fuente de factores entre unidades: identidad, magnitud común y, para las propias, las reglas de la empresa. */
public class EquivalenciaUnidad {

    private final MedidasUnidad medidas;
    private final ReglasConversion reglas;

    public EquivalenciaUnidad(MedidasUnidad medidas, ReglasConversion reglas) {
        this.medidas = medidas;
        this.reglas = reglas;
    }

    /** {@code regla} es nula en la identidad y en las conversiones universales. */
    public record Resolucion(Equivalencia equivalencia, ReglaConversion regla, boolean inversa) {}

    public Optional<Equivalencia> resolver(long empresaId, Long productoId, long origenId, long destinoId) {
        return explicar(empresaId, productoId, origenId, destinoId).map(Resolucion::equivalencia);
    }

    public Optional<Resolucion> explicar(long empresaId, Long productoId, long origenId, long destinoId) {
        if (origenId == destinoId) {
            return Optional.of(new Resolucion(Equivalencia.IDENTIDAD, null, false));
        }
        return universal(empresaId, origenId, destinoId)
                .map(e -> new Resolucion(e, null, false))
                .or(() -> reglas.buscar(empresaId, productoId, origenId, destinoId).map(regla -> {
                    boolean inversa = regla.unidadOrigenId() != origenId;
                    var directa = regla.equivalencia();
                    return new Resolucion(inversa ? directa.inversa() : directa, regla, inversa);
                }));
    }

    private Optional<Equivalencia> universal(long empresaId, long origenId, long destinoId) {
        return medidas.medida(empresaId, origenId).flatMap(origen -> medidas.medida(empresaId, destinoId)
                .filter(origen::comparableCon)
                .map(destino -> new Equivalencia(origen.factorReferencia(), destino.factorReferencia())));
    }
}
