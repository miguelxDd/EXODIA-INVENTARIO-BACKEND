package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Codigos reservados y su ZPL")
public record RangoEtiquetasResponse(String desde, String hasta, List<String> codigos, String zpl) {}
