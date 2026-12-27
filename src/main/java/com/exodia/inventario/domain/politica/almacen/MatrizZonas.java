package com.exodia.inventario.domain.politica.almacen;

import com.exodia.inventario.domain.enums.TipoZona;

public class MatrizZonas implements PoliticaZonas {

    private static final int NEUTRA = 2;

    @Override
    public ReglaZona de(TipoZona zona) {
        TipoZona tipo = zona == null ? TipoZona.GENERAL : zona;
        return switch (tipo) {
            case GENERAL -> libre(tipo, "General", NEUTRA, "Almacenaje sin restricciones",
                    "Es la zona por defecto");
            case PICKING -> libre(tipo, "Picking", 1, "Se surte primero desde aquí", null);
            case RESERVA -> libre(tipo, "Reserva", 3, "Reabastece; se surte después de picking y general", null);
            case BULK -> libre(tipo, "Bulto", 4, "Almacenaje a granel; es lo último que se surte", null);
            case DESPACHO -> libre(tipo, "Despacho", 0, "Preparación antes de la salida: lo puesto aquí sale primero",
                    null);
            case RECIBO -> retenida(tipo, "Recibo", false,
                    "No se vende ni se reserva hasta reubicar; destino por defecto de las recepciones");
            case CUARENTENA -> retenida(tipo, "Cuarentena", true,
                    "No se vende ni se reserva; entrar o salir exige un motivo");
            case DEVOLUCIONES -> retenida(tipo, "Devoluciones", false, "No se vende ni se reserva hasta reubicar");
            case MERMA -> retenida(tipo, "Merma", false,
                    "No se vende ni se reserva; aquí se aparta lo que se dará de baja");
        };
    }

    private static ReglaZona libre(TipoZona tipo, String nombre, int prioridad, String efecto, String motivoFijo) {
        return new ReglaZona(tipo, nombre, true, true, false, prioridad, efecto, motivoFijo);
    }

    private static ReglaZona retenida(TipoZona tipo, String nombre, boolean exigeMotivo, String efecto) {
        return new ReglaZona(tipo, nombre, false, false, exigeMotivo, NEUTRA, efecto, null);
    }
}
