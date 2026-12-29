package com.exodia.inventario.aplicacion.acceso;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Consolida o modifica todas las bodegas: con el alcance restringido responde 404 {@code ACC-105}. */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ExigeTodaLaEmpresa {
}
