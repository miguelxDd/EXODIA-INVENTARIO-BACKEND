package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.modelo.contenedor.Contenedor;

import java.util.Optional;

public interface PoliticaUbicacionDespachable {

    Optional<String> impedimento(Contenedor contenedor);
}
