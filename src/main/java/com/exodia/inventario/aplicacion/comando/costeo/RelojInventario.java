package com.exodia.inventario.aplicacion.comando.costeo;

import com.exodia.sesion.FechaNegocio;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/** El día es el de la empresa; los cortes contables ya guardados se leen en hora de El Salvador. */
@Component
public class RelojInventario {

    public static final ZoneId ZONA = ZoneId.of("America/El_Salvador");

    public OffsetDateTime ahora() {
        return OffsetDateTime.now();
    }

    public LocalDate hoy() {
        return ahora().atZoneSameInstant(FechaNegocio.zona()).toLocalDate();
    }

    public static LocalDate fecha(OffsetDateTime instante) {
        return instante.atZoneSameInstant(ZONA).toLocalDate();
    }
}
