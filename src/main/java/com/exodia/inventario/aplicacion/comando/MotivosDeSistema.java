package com.exodia.inventario.aplicacion.comando;

import java.util.List;
import java.util.Map;

/** Motivos con los que nace cada empresa; los puede renombrar o desactivar. Las existentes, por V462. */
final class MotivosDeSistema {

    static final List<Map.Entry<String, String>> TODOS = List.of(
            Map.entry("FALTANTE_TRASLADO", "Faltante en el traslado"),
            Map.entry("DIFERENCIA_CONTEO", "Diferencia de conteo"),
            Map.entry("PRODUCTO_DANADO", "Producto dañado"),
            Map.entry("PRODUCTO_VENCIDO", "Producto vencido"),
            Map.entry("ERROR_REGISTRO", "Error de registro"),
            Map.entry("OTRO", "Otro motivo"));

    private MotivosDeSistema() {
    }
}
