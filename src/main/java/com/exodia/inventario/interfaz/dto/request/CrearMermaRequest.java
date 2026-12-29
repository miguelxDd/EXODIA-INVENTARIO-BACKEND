package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.MotivoMermaCodigo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@Schema(description = "Peticion para registrar una merma manual")
public record CrearMermaRequest(
    @Schema(description = "ID del contenedor; vacio si se envia codigoBarras") @EnAlcance(RecursoBodega.CONTENEDOR) Long contenedorId,
    @Schema(description = "Cantidad de merma") @NotNull @Positive BigDecimal cantidadMerma,
    @Schema(description = "Motivo estructurado de la merma") MotivoMermaCodigo motivoCodigo,
    @Schema(description = "Comentarios") String comentarios,
    @jakarta.validation.Valid @Schema(description = "Documento de respaldo") DocumentoRequest documento,
    @Schema(description = "Cliente o proveedor relacionado") Long terceroId,
    @Schema(description = "Codigo de barras o SSCC leido") @EnAlcance(RecursoBodega.CONTENEDOR_CODIGO) String codigoBarras
) {
    public CrearMermaRequest(Long contenedorId, java.math.BigDecimal cantidadMerma, MotivoMermaCodigo motivoCodigo,
                             String comentarios, DocumentoRequest documento, Long terceroId) {
        this(contenedorId, cantidadMerma, motivoCodigo, comentarios, documento, terceroId, null);
    }

    public CrearMermaRequest(Long contenedorId, java.math.BigDecimal cantidadMerma, MotivoMermaCodigo motivoCodigo,
                             String comentarios) {
        this(contenedorId, cantidadMerma, motivoCodigo, comentarios, null, null, null);
    }
}
