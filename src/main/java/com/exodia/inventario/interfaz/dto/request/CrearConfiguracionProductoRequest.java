package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = "Peticion para crear configuracion de producto")
public record CrearConfiguracionProductoRequest(
    @Schema(description = "ID del producto") @NotNull Long productoId,
    @Schema(description = "Sin efecto: manda la ficha de Catalogo", deprecated = true) Boolean manejaLote,
    @Schema(description = "Sin efecto: manda la ficha de Catalogo", deprecated = true) Boolean manejaVencimiento,
    @Schema(description = "Tolerancia de merma") BigDecimal toleranciaMerma,
    @Schema(description = "Sin efecto: manda la ficha de Catalogo", deprecated = true) Long unidadBaseId
) {}
