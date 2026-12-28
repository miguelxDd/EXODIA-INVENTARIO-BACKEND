package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Peticion para actualizar configuracion de producto")
public record ActualizarConfiguracionProductoRequest(
    @Schema(description = "Sin efecto: manda la ficha de Catalogo", deprecated = true) Boolean manejaLote,
    @Schema(description = "Sin efecto: manda la ficha de Catalogo", deprecated = true) Boolean manejaVencimiento,
    @Schema(description = "Tolerancia de merma") BigDecimal toleranciaMerma,
    @Schema(description = "Sin efecto: manda la ficha de Catalogo", deprecated = true) Long unidadBaseId
) {}
