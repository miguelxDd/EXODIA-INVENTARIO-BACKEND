package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.modelo.contenedor.Contenedor;

import java.util.Comparator;

public class OrdenSalidaFefo implements PoliticaOrdenSalida {

    @Override
    public String codigo() {
        return "FEFO";
    }

    @Override
    public Comparator<Contenedor> orden() {
        return Comparator
                .comparing(Contenedor::getFechaVencimiento, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Contenedor::getCreadoEn, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Contenedor::getId);
    }
}
