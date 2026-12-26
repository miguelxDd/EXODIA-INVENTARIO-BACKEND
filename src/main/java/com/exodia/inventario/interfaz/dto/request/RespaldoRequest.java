package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;

@Schema(description = "Documento y tercero de una salida")
public record RespaldoRequest(@Valid DocumentoRequest documento, Long terceroId) {}
