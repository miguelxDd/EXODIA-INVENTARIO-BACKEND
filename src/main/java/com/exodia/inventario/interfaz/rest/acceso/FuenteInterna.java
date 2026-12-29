package com.exodia.inventario.interfaz.rest.acceso;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Manejador que además sirve a otro servicio por {@code /interno} en nombre de un usuario. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface FuenteInterna {
    /** El reporte que la lee exige al usuario {@code inventario.costo.consultar}, así que lleva costos. */
    boolean valorizada() default false;
}
