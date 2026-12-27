package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;

import java.util.Optional;

public interface PoliticaUbicacionReservable {

    Optional<String> impedimento(Ubicacion ubicacion);
}
