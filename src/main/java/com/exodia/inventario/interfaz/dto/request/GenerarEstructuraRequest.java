package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.TipoNodo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Plan para montar una bodega de una vez: niveles anidados y, opcionalmente, ubicaciones en la hoja")
public record GenerarEstructuraRequest(
        @Schema(description = "Nodo bajo el que se genera; vacio para la raiz de la bodega") @EnAlcance(RecursoBodega.NODO) Long padreId,
        @Schema(description = "Si es true devuelve lo que se crearia sin crearlo ni exigir Idempotency-Key") Boolean simular,
        @NotEmpty @Size(max = 4) @Valid
        @Schema(description = "De arriba abajo: cada nivel se crea bajo cada nodo del anterior") List<Nivel> niveles,
        @Valid @Schema(description = "Ubicaciones a crear bajo cada nodo del ultimo nivel") Ubicaciones ubicaciones
) {

    @Schema(description = "Un nivel del plan: cantidad de nodos por padre y patron de numeracion")
    public record Nivel(
            @NotNull @Schema(description = "ZONA, PASILLO, ESTANTE o NIVEL") TipoNodo tipo,
            @NotNull @Min(1) @Max(1000) @Schema(description = "Nodos por cada padre") Integer cantidad,
            @Size(max = 10) @Pattern(regexp = "[A-Za-z0-9]*", message = "solo letras y números")
            @Schema(description = "Prefijo del segmento; por defecto el del tipo (Z, P, E o N)") String prefijo,
            @Min(0) @Schema(description = "Primer numero; por defecto 1") Integer desde,
            @Min(1) @Max(6) @Schema(description = "Digitos con relleno de ceros; por defecto 2") Integer digitos
    ) {}

    @Schema(description = "Patron de las ubicaciones de cada hoja")
    public record Ubicaciones(
            @NotNull @Min(1) @Max(1000) @Schema(description = "Ubicaciones por hoja") Integer cantidad,
            @Size(max = 10) @Pattern(regexp = "[A-Za-z0-9]*", message = "solo letras y números")
            @Schema(description = "Prefijo de la posicion; vacio por defecto") String prefijo,
            @Min(0) @Schema(description = "Primer numero; por defecto 1") Integer desde,
            @Min(1) @Max(6) @Schema(description = "Digitos con relleno de ceros; por defecto 2") Integer digitos,
            @Schema(description = "Tipo de ubicacion; GENERAL por defecto") String tipoUbicacion,
            @Schema(description = "Tipo de zona funcional") String tipoZona,
            @Size(max = 20) @Schema(description = "Ambiente") String ambiente
    ) {}
}
