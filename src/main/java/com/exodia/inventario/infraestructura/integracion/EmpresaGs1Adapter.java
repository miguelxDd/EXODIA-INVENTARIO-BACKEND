package com.exodia.inventario.infraestructura.integracion;

import java.util.Optional;

public interface EmpresaGs1Adapter {

    Optional<Gs1> consultar(long empresaId);

    /** {@code prefijo} es nulo si la empresa no tiene prefijo GS1. */
    record Gs1(String prefijo, int digitoExtension) {
    }

    default Optional<Identidad> identidad(long empresaId) {
        return Optional.empty();
    }

    record Identidad(String codigo, String nombre) {}
}
