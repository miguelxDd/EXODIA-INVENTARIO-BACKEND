package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos editables de un nodo; el codigo compuesto no cambia porque esta impreso en las etiquetas")
public record ActualizarNodoRequest(
        @NotNull @Schema(description = "Version leida del nodo; si cambio, responde 409") Long version,
        @Size(min = 1, max = 200) @Schema(description = "Nombre descriptivo") String nombre,
        @Size(max = 100) @Pattern(regexp = "[\\x20-\\x7E]*", message = "solo ASCII imprimible")
        @Schema(description = "Valor impreso en la etiqueta") String codigoBarras,
        @Schema(description = "Posicion entre hermanos") Integer orden
) {}
