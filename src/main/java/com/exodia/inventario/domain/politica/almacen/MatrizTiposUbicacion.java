package com.exodia.inventario.domain.politica.almacen;

import com.exodia.inventario.domain.enums.TipoUbicacion;

public class MatrizTiposUbicacion implements PoliticaTiposUbicacion {

    @Override
    public ReglaTipoUbicacion de(TipoUbicacion tipo) {
        return switch (tipo) {
            case GENERAL -> new ReglaTipoUbicacion(tipo, "General", true, false, "Sin restricciones",
                    "Es el tipo por defecto");
            case STANDBY -> new ReglaTipoUbicacion(tipo, "Standby", false, false,
                    "Retiene stock: no se surte ni se vende", "El standby de las bodegas lo necesita");
            case TEMPORAL -> new ReglaTipoUbicacion(tipo, "Temporal", true, false,
                    "Paso de producto terminado", "Se crea sola en las bodegas de producto terminado");
            case RECEPCION -> new ReglaTipoUbicacion(tipo, "Recepción", true, false,
                    "Destino por defecto de las recepciones si no hay zona de recibo", null);
            case PRODUCCION -> new ReglaTipoUbicacion(tipo, "Producción", true, true,
                    "Retirado: no tiene reglas propias", "Está retirado");
        };
    }
}
