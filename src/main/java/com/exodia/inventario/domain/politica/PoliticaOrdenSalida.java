package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.modelo.contenedor.Contenedor;

import java.util.Comparator;

public interface PoliticaOrdenSalida {

    String codigo();

    Comparator<Contenedor> orden();
}
