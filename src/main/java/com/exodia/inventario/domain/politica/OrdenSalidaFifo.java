package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.modelo.contenedor.Contenedor;

import java.util.Comparator;

public class OrdenSalidaFifo implements PoliticaOrdenSalida {

    @Override
    public String codigo() {
        return "FIFO";
    }

    @Override
    public Comparator<Contenedor> orden() {
        return Comparator
                .comparing(Contenedor::getCreadoEn, Comparator.nullsLast(Comparator.<java.time.OffsetDateTime>naturalOrder()))
                .thenComparing(Contenedor::getId);
    }
}
