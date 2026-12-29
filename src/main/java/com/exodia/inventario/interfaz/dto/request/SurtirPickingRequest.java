package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@Schema(description = "Surtido de una linea: el contenedor se indica por id o por el codigo escaneado")
public record SurtirPickingRequest(
    @Schema(description = "ID del contenedor") @EnAlcance(RecursoBodega.CONTENEDOR) Long contenedorId,
    @Schema(description = "Codigo de barras leido") @EnAlcance(RecursoBodega.CONTENEDOR_CODIGO) String codigoBarras,
    @Schema(description = "Cantidad tomada") @NotNull @Positive BigDecimal cantidad
) {
    @AssertTrue(message = "Indique contenedorId o codigoBarras, solo uno")
    @Schema(hidden = true)
    public boolean isContenedorIndicado() {
        return (contenedorId == null) != (codigoBarras == null || codigoBarras.isBlank());
    }
}
