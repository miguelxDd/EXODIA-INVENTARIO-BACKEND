package com.exodia.inventario.exception;

import java.util.Locale;
import java.util.Map;

public class EntidadNoEncontradaException extends InventarioException {

    private static final Map<String, String> ACENTOS = Map.of("Ubicacion", "Ubicación", "Recepcion", "Recepción",
            "Fisico", "físico", "Numero", "Número", "Configuracion", "Configuración", "Conversion", "Conversión",
            "Operacion", "Operación");

    public EntidadNoEncontradaException(String entidad, Long id) {
        super("INV-010", 404, "No se encontró el registro: " + legible(entidad));
    }

    public EntidadNoEncontradaException(String entidad, String referencia) {
        super("INV-010", 404, "No se encontró el registro: " + legible(entidad) + " '" + referencia + "'");
    }

    private static String legible(String entidad) {
        var texto = new StringBuilder();
        for (String palabra : entidad.split("(?<=[a-z])(?=[A-Z])| ")) {
            String p = ACENTOS.getOrDefault(palabra, palabra);
            texto.append(texto.isEmpty() ? p : " " + p.toLowerCase(Locale.ROOT));
        }
        return texto.toString();
    }
}
