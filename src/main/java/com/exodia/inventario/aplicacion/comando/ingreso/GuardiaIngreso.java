package com.exodia.inventario.aplicacion.comando.ingreso;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class GuardiaIngreso {

    private final List<ReglaIngreso> reglas;

    public void exigir(Ingreso ingreso) {
        reglas.forEach(r -> r.exigir(ingreso));
    }
}
