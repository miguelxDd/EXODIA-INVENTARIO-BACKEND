package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.MotivoReemplazo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Reemplazo de la etiqueta de una ubicacion o un nodo")
public record ReemplazarEtiquetaRequest(
    @NotNull @Schema(description = "DANADA, PERDIDA o RECODIFICACION") MotivoReemplazo motivo,
    @Size(max = 100) @Pattern(regexp = "[\\x20-\\x7E]*", message = "solo ASCII imprimible")
    @Schema(description = "Codigo nuevo; vacio lo genera el sistema") String codigoNuevo,
    @Size(max = 500) @Schema(description = "Comentarios") String comentarios
) {}
