package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.MotivoMermaCodigo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@Schema(description = "Apartar stock en la zona de merma antes de darlo de baja")
public record ApartarMermaRequest(
    @Schema(description = "ID del contenedor; vacio si se envia codigoBarras") @EnAlcance(RecursoBodega.CONTENEDOR) Long contenedorId,
    @Schema(description = "Codigo de barras o SSCC leido") @EnAlcance(RecursoBodega.CONTENEDOR_CODIGO) String codigoBarras,
    @NotNull @Positive @Schema(description = "Cantidad a apartar") BigDecimal cantidad,
    @Schema(description = "Ubicacion de la zona de merma; vacio usa la de la bodega") @EnAlcance(RecursoBodega.UBICACION) Long ubicacionId,
    @NotNull @Schema(description = "Motivo estructurado") MotivoMermaCodigo motivoCodigo,
    @Schema(description = "Comentarios") String comentarios
) {}
