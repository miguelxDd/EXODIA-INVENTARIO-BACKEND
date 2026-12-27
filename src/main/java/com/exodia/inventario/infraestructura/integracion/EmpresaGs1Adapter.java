package com.exodia.inventario.infraestructura.integracion;

import java.util.Optional;

public interface EmpresaGs1Adapter {

    /** Vacío si no hay canal interno configurado con Configuración. */
    Optional<Gs1> consultar(long empresaId);

    /** {@code prefijo} es nulo si la empresa no tiene prefijo GS1. */
    record Gs1(String prefijo, int digitoExtension) {
    }
}
