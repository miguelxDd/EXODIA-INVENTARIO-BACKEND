package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.modelo.contenedor.Contenedor;

import java.time.LocalDate;
import java.util.Optional;

public interface PoliticaLoteVendible {

    Optional<String> impedimento(Contenedor contenedor, LocalDate hoy, boolean venderVencidos);
}
