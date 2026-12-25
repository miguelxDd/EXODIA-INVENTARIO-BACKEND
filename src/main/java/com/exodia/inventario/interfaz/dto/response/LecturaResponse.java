package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.enums.TipoLectura;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Entidad de Inventario identificada por un codigo leido con lector laser o camara")
public record LecturaResponse(
        @Schema(description = "Tipo de entidad que corresponde al codigo") TipoLectura tipo,
        @Schema(description = "ID de la entidad") Long id,
        @Schema(description = "Codigo leido, tal como esta registrado") String codigo,
        @Schema(description = "Descripcion corta para mostrar al operario") String descripcion,
        @Schema(description = "Bodega de la entidad, si aplica") Long bodegaId,
        @Schema(description = "Producto del contenedor, si aplica") Long productoId
) {
}
