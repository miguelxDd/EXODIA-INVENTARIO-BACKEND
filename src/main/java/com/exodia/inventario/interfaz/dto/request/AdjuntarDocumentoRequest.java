package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Documento que llega despues del movimiento, por ejemplo el DTE de una venta despachada")
public record AdjuntarDocumentoRequest(
        @NotNull ReferenciaRespaldo tipoReferencia,
        @NotNull @Positive Long referenciaId,
        @NotNull @Valid DocumentoRequest documento,
        Long terceroId) {}
