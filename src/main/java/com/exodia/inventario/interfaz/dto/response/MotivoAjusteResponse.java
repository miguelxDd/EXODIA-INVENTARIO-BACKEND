package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Motivo de ajuste de la empresa")
public record MotivoAjusteResponse(Long id, String codigo, String nombre, String descripcion, Boolean activo) {}
