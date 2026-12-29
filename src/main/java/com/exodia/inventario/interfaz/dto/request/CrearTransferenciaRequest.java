package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Datos para crear una transferencia entre bodegas")
public record CrearTransferenciaRequest(
    @NotNull @Schema(description = "ID de la bodega origen") @EnAlcance(RecursoBodega.BODEGA) Long bodegaOrigenId,
    @NotNull @Schema(description = "ID de la bodega destino") Long bodegaDestinoId,
    @NotBlank @Pattern(regexp = "POR_CONTENEDOR|POR_PRODUCTO", message = "debe ser POR_CONTENEDOR o POR_PRODUCTO")
    @Schema(description = "Tipo: POR_CONTENEDOR o POR_PRODUCTO") String tipoTransferencia,
    @Size(max = 2000) @Schema(description = "Comentarios") String comentarios,
    @NotEmpty @Valid @Schema(description = "Lineas de la transferencia") List<@NotNull TransferenciaLineaRequest> lineas
) {}
