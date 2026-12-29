package com.exodia.inventario.aplicacion.acceso;

import com.exodia.inventario.domain.enums.RecursoBodega;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** El valor identifica un recurso cuya bodega debe estar en el alcance; si no, 404 {@code ACC-105}. */
@Target({ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface EnAlcance {
    RecursoBodega value();
}
