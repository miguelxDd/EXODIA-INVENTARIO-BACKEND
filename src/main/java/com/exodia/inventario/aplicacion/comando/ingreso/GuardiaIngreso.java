package com.exodia.inventario.aplicacion.comando.ingreso;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** Punto único por el que pasa todo cambio de ubicación de stock. */
@Component
@RequiredArgsConstructor
public class GuardiaIngreso {

    private final List<ReglaIngreso> reglas;

    public void exigir(Ingreso ingreso) {
        reglas.forEach(r -> r.exigir(ingreso));
    }
}
