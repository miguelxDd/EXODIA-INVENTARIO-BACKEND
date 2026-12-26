package com.exodia.inventario.infraestructura.integracion;

import java.util.Optional;

public interface TerceroAdapter {

    /** Vacío si Catálogo no responde: la copia del nombre no detiene un movimiento. */
    Optional<Tercero> describir(Long empresaId, Long terceroId);

    record Tercero(String nombre, String codigoPais) {}
}
