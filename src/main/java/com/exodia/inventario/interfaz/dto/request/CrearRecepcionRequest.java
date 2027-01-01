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

@Schema(description = "Datos para crear una recepcion de inventario")
public record CrearRecepcionRequest(
    @NotNull @Schema(description = "ID de la bodega destino") @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @NotBlank @Pattern(regexp = "MANUAL|ORDEN_COMPRA|TRANSFERENCIA|PRODUCCION|DEVOLUCION|SALDO_INICIAL|CONSIGNACION",
        message = "no es un tipo de recepción conocido") @Schema(description = "Tipo de recepcion: MANUAL, ORDEN_COMPRA, TRANSFERENCIA, PRODUCCION, DEVOLUCION, SALDO_INICIAL, CONSIGNACION (proveedor obligatorio, sin precio ni merma)") String tipoRecepcion,
    @Schema(description = "ID de la referencia de origen (orden de compra, transferencia, etc.)") Long referenciaOrigenId,
    @Schema(description = "ID del proveedor") Long proveedorId,
    @Size(max = 2000) @Schema(description = "Comentarios") String comentarios,
    @NotEmpty @Valid @Schema(description = "Lineas de la recepcion") List<@NotNull RecepcionLineaRequest> lineas,
    @Valid @Schema(description = "Documento de respaldo (art. 142-A)") DocumentoRequest documento
) {
    public CrearRecepcionRequest(Long bodegaId, String tipoRecepcion, Long referenciaOrigenId, Long proveedorId,
                                 String comentarios, List<RecepcionLineaRequest> lineas) {
        this(bodegaId, tipoRecepcion, referenciaOrigenId, proveedorId, comentarios, lineas, null);
    }
}
