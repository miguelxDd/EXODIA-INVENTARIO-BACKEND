package com.exodia.inventario.aplicacion.comando.uso;

import com.exodia.inventario.exception.EnUsoException;

import java.util.List;

public interface VerificadorUso<T> {

    /** Bloquea el registro hasta el final de la transacción y describe lo que impide desactivarlo. */
    List<String> usos(T agregado);

    String descripcion(T agregado);

    default void exigirSinUso(T agregado) {
        List<String> usos = usos(agregado);
        if (!usos.isEmpty()) {
            throw new EnUsoException("No se puede desactivar " + descripcion(agregado) + ": " + String.join(", ", usos));
        }
    }
}
