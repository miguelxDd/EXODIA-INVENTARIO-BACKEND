package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.enums.TipoLectura;
import java.math.BigDecimal;
import java.time.LocalDate;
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
        @Schema(description = "Producto del contenedor, si aplica") Long productoId,
        @Schema(description = "SSCC leido") String sscc,
        @Schema(description = "GTIN-14 leido") String gtin14,
        @Schema(description = "Presentacion de Catalogo que corresponde al GTIN") Long presentacionId,
        @Schema(description = "Numero de lote leido o del contenedor") String numeroLote,
        @Schema(description = "Vencimiento leido o del contenedor") LocalDate fechaVencimiento,
        @Schema(description = "Cantidad leida, o saldo del contenedor leido por SSCC") BigDecimal cantidad,
        @Schema(description = "Numero de serie leido") String serie
) {
    public LecturaResponse(TipoLectura tipo, Long id, String codigo, String descripcion, Long bodegaId, Long productoId) {
        this(tipo, id, codigo, descripcion, bodegaId, productoId, null, null, null, null, null, null, null);
    }
}
