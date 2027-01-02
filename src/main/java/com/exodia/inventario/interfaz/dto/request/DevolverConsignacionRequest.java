package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Devolucion al proveedor de mercaderia consignada que no se vendio")
public record DevolverConsignacionRequest(
        @NotNull @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
        @NotNull @Positive Long proveedorId,
        @Size(max = 2000) String comentarios,
        @NotEmpty @Size(max = 500) List<@NotNull @Valid Linea> lineas
) {
    public record Linea(@NotNull @Positive Long contenedorId,
                        @NotNull @Positive @Digits(integer = 12, fraction = 6) BigDecimal cantidad) {}
}
