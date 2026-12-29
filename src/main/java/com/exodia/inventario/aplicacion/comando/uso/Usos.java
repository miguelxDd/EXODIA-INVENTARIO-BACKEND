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

    Usos nombrar(List<String> documentos, String uno, String varios) {
        if (!documentos.isEmpty()) {
            String primeros = String.join(", ", documentos.subList(0, Math.min(documentos.size(), 10)));
            encontrados.add(documentos.size() + " " + (documentos.size() == 1 ? uno : varios)
                    + " (" + primeros + (documentos.size() > 10 ? ", …" : "") + ")");
        }
        return this;
    }

    List<String> lista() {
        return encontrados;
    }
}
