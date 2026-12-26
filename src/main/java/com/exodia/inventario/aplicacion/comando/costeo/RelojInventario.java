package com.exodia.inventario.aplicacion.comando.costeo;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/** Las fechas contables son las de El Salvador, no las del servidor. */
@Component
public class RelojInventario {

    public static final ZoneId ZONA = ZoneId.of("America/El_Salvador");

    public OffsetDateTime ahora() {
        return OffsetDateTime.now();
    }

    public LocalDate hoy() {
        return fecha(ahora());
    }

    public static LocalDate fecha(OffsetDateTime instante) {
        return instante.atZoneSameInstant(ZONA).toLocalDate();
    }
}
