package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.TipoNodo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para crear un nodo de la estructura fisica de una bodega")
public record CrearNodoRequest(
        @NotNull @Schema(description = "Bodega a la que pertenece") @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
        @Schema(description = "Nodo padre; vacio para colgarlo de la raiz de la bodega") @EnAlcance(RecursoBodega.NODO) Long padreId,
        @NotNull @Schema(description = "ZONA, PASILLO, ESTANTE o NIVEL") TipoNodo tipo,
        @NotBlank @Size(max = 20) @Pattern(regexp = "[A-Za-z0-9 .-]+", message = "solo letras, números, espacio, punto y guion")
        @Schema(description = "Parte propia del codigo; se normaliza a mayusculas y toma el prefijo del tipo si no lo trae (3 en un pasillo da P3)")
        String segmento,
        @Size(max = 200) @Schema(description = "Nombre descriptivo; por defecto el segmento") String nombre,
        @Size(max = 100) @Pattern(regexp = "[\\x20-\\x7E]*", message = "solo ASCII imprimible")
        @Schema(description = "Valor impreso en la etiqueta; por defecto codigo de la bodega y codigo completo del nodo") String codigoBarras,
        @Schema(description = "Posicion entre hermanos; por defecto 0") Integer orden
) {}
