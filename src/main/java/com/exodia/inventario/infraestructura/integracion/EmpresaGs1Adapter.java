package com.exodia.inventario.infraestructura.integracion;

import java.util.Optional;

public interface EmpresaGs1Adapter {

    /** Vacío si no hay canal interno configurado con Configuración. */
    Optional<Gs1> consultar(long empresaId);

    /** {@code prefijo} es nulo si la empresa no tiene prefijo GS1. */
    record Gs1(String prefijo, int digitoExtension) {
    }

    /** Código y nombre de una empresa activa, para proyectarla cuando quien llama es otro servicio. */
    default Optional<Identidad> identidad(long empresaId) {
        return Optional.empty();
    }

    record Identidad(String codigo, String nombre) {}
}
