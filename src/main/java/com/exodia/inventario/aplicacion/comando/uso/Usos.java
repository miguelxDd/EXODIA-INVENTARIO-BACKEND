package com.exodia.inventario.aplicacion.comando.uso;

import java.util.ArrayList;
import java.util.List;

final class Usos {

    private final List<String> encontrados = new ArrayList<>();

    Usos contar(long cantidad, String uno, String varios) {
        if (cantidad > 0) {
            encontrados.add(cantidad + " " + (cantidad == 1 ? uno : varios));
        }
        return this;
    }

    List<String> lista() {
        return encontrados;
    }
}
